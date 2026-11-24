package com.novarium.mission.service;

import com.novarium.common.event.GameEvent;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.DataIntegrity;
import com.novarium.common.exception.ErrorCode;
import com.novarium.inventory.service.InventoryService;
import com.novarium.magic.service.SpellBook;
import com.novarium.mission.domain.Mission;
import com.novarium.mission.domain.MissionChain;
import com.novarium.mission.domain.MissionCondition;
import com.novarium.mission.domain.MissionStatus;
import com.novarium.mission.domain.MissionType;
import com.novarium.mission.domain.StudentMission;
import com.novarium.mission.dto.MissionDtos.MissionResponse;
import com.novarium.mission.dto.MissionDtos.ReportResponse;
import com.novarium.mission.dto.MissionDtos.RewardResponse;
import com.novarium.mission.repository.MissionRepository;
import com.novarium.mission.repository.StudentMissionRepository;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 메인 미션 (docs/03 §9.1, docs/04 미션 API). 수락 → (도메인 이벤트로 진행도 집계) → 보고하면 보상.
 *
 * <p>진행도는 각 도메인이 발행한 {@link GameEvent}를 같은 트랜잭션에서 받아 센다. 전투 보상이 롤백되면 처치 수도 같이 롤백된다.
 */
@Service
public class MissionService {

  private final StudentRepository studentRepository;
  private final MissionRepository missionRepository;
  private final StudentMissionRepository studentMissionRepository;
  private final InventoryService inventoryService;
  private final SpellBook spellBook;
  private final StudentBalance studentBalance;
  private final GrowthRule growthRule;
  private final Clock clock;

  public MissionService(
      StudentRepository studentRepository,
      MissionRepository missionRepository,
      StudentMissionRepository studentMissionRepository,
      InventoryService inventoryService,
      SpellBook spellBook,
      StudentBalance studentBalance,
      GrowthBalance growthBalance,
      Clock clock) {
    this.studentRepository = studentRepository;
    this.missionRepository = missionRepository;
    this.studentMissionRepository = studentMissionRepository;
    this.inventoryService = inventoryService;
    this.spellBook = spellBook;
    this.studentBalance = studentBalance;
    this.growthRule = growthBalance.rule();
    this.clock = clock;
  }

  /** 메인 미션 목록 (체인 순서) + 상태 + 진행도 */
  @Transactional(readOnly = true)
  public List<MissionResponse> list(Long accountId) {
    Student student = student(accountId);
    List<Mission> missions = missionRepository.findAllByOrderBySeq();
    Map<String, StudentMission> rows = rows(student);
    Map<String, MissionStatus> statuses = MissionChain.statuses(missions, rows);
    return missions.stream()
        .map(m -> response(m, statuses.get(m.getCode()), rows.get(m.getCode())))
        .toList();
  }

  /** 학생의 미션 하나의 상태 (진급 시험 응시 조건 확인용) */
  @Transactional(readOnly = true)
  public MissionStatus status(Long studentId, String code) {
    List<Mission> missions = missionRepository.findAllByOrderBySeq();
    find(missions, code);
    Map<String, StudentMission> rows =
        studentMissionRepository.findByStudentId(studentId).stream()
            .collect(Collectors.toMap(StudentMission::getMissionCode, Function.identity()));
    return MissionChain.statuses(missions, rows).get(code);
  }

  /** 수락. 앞 미션을 끝냈어야 하고 한 번만 받는다 */
  @Transactional
  public MissionResponse accept(Long accountId, String code) {
    Student student = student(accountId);
    List<Mission> missions = missionRepository.findAllByOrderBySeq();
    Mission mission = find(missions, code);
    MissionStatus status = MissionChain.statuses(missions, rows(student)).get(code);
    switch (status) {
      case LOCKED -> throw new BusinessException(ErrorCode.MISSION_LOCKED);
      case IN_PROGRESS, REPORTABLE, COMPLETED ->
          throw new BusinessException(ErrorCode.MISSION_ALREADY_ACCEPTED);
      case AVAILABLE -> {}
    }

    StudentMission row =
        StudentMission.accept(
            student.getId(), mission, alreadySatisfied(student, mission), clock.instant());
    try {
      // 새 행 INSERT를 바로 실행: 같은 수락 두 개가 동시에 '아직 없음'을 통과하면 PK가 막는다
      studentMissionRepository.saveAndFlush(row);
    } catch (DataIntegrityViolationException e) {
      if (DataIntegrity.violates(e, "pk_student_mission")) {
        throw new BusinessException(ErrorCode.MISSION_ALREADY_ACCEPTED);
      }
      throw e;
    }
    return response(mission, row.status(mission), row);
  }

  /**
   * 보고: 조건을 채운 미션을 완료하고 보상을 준다. 완료 표시·경험치·별가루·학점·아이템·진급이 한 트랜잭션.
   *
   * <p>보상 두 번 방지: ① 이미 완료면 409 ② 같은 보고가 동시에 오면 @Version으로 나중 커밋이 실패 (409)
   */
  @Transactional
  public ReportResponse report(Long accountId, String code) {
    Student student = student(accountId);
    Mission mission = find(missionRepository.findAllByOrderBySeq(), code);
    StudentMission row =
        studentMissionRepository
            .findById(new StudentMission.Key(student.getId(), code))
            .orElseThrow(() -> new BusinessException(ErrorCode.MISSION_NOT_ACCEPTED));
    switch (row.status(mission)) {
      case COMPLETED -> throw new BusinessException(ErrorCode.MISSION_ALREADY_COMPLETED);
      case IN_PROGRESS -> throw new BusinessException(ErrorCode.MISSION_NOT_REPORTABLE);
      case REPORTABLE -> {}
      case LOCKED, AVAILABLE -> throw new IllegalStateException("행이 있는 미션은 잠김·수락 가능일 수 없다");
    }

    row.complete(mission, clock.instant());
    // 미션 행(@Version)을 먼저 flush: 동시 보고는 인벤토리 INSERT보다 먼저 버전 충돌(409)로 걸러진다
    studentMissionRepository.saveAndFlush(row);

    student.gainStardust(mission.getRewardStardust(), studentBalance.maxStardust());
    student.gainCredits(mission.getRewardCredits());
    List<String> items = mission.rewardItemCodes();
    if (!items.isEmpty()) inventoryService.addAll(student.getId(), items);
    // 진급을 먼저: 상한이 풀린 뒤 경험치를 받아야 쌓인 경험치까지 레벨로 바뀐다
    int levelBefore = student.getLevel();
    if (mission.isRewardPromote()) student.promote(growthRule);
    student.gainExp(mission.getRewardExp(), growthRule);
    return new ReportResponse(
        response(mission, MissionStatus.COMPLETED, row),
        student.getLevel() - levelBefore,
        student.getLevel(),
        student.getExp(),
        student.getYear(),
        student.getStardust(),
        student.getCredits());
  }

  /**
   * 도메인 이벤트로 진행 중 미션의 진행도를 올린다. 발행한 쪽(전투·수업·대화)의 트랜잭션에 반드시 참여한다 — 따로 커밋되면 보상은 롤백됐는데 처치 수만 남을 수 있다.
   */
  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void on(GameEvent event) {
    List<StudentMission> inProgress =
        studentMissionRepository.findByStudentIdAndState(
            event.studentId(), StudentMission.State.IN_PROGRESS);
    if (inProgress.isEmpty()) return;
    // 같은 트랜잭션에서 이미 읽은 학생이라 보통 추가 쿼리 없이 영속성 컨텍스트에서 나온다
    Student student = studentRepository.findById(event.studentId()).orElseThrow();
    Instant now = clock.instant();
    for (StudentMission row : inProgress) {
      Mission mission = missionRepository.findById(row.getMissionCode()).orElseThrow();
      if (MissionCondition.counts(
          mission.getType(), mission.getTarget(), event, student.getMainElement())) {
        row.advance(mission, 1, now);
      }
    }
  }

  /** 수락 때 이미 채운 양. 다른 원소 1단계를 먼저 배워 둔 경우만 해당 (사용자 결정 2026-11-24) */
  private int alreadySatisfied(Student student, Mission mission) {
    if (mission.getType() != MissionType.LEARN) return 0; // 마법 목록은 LEARN일 때만 읽는다
    int learned =
        (int)
            spellBook.learnedDefinitions(student).stream()
                .filter(s -> s.getTier() == 1 && s.getElement() != student.getMainElement())
                .count();
    return MissionCondition.alreadySatisfied(
        mission.getType(), mission.getTarget(), mission.getCount(), learned);
  }

  private Map<String, StudentMission> rows(Student student) {
    return studentMissionRepository.findByStudentId(student.getId()).stream()
        .collect(Collectors.toMap(StudentMission::getMissionCode, Function.identity()));
  }

  private static Mission find(List<Mission> missions, String code) {
    return missions.stream()
        .filter(m -> m.getCode().equals(code))
        .findFirst()
        .orElseThrow(() -> new BusinessException(ErrorCode.MISSION_NOT_FOUND));
  }

  private static MissionResponse response(Mission m, MissionStatus status, StudentMission row) {
    return new MissionResponse(
        m.getCode(),
        m.getSeq(),
        m.getNpcCode(),
        m.getType(),
        m.getTarget(),
        status,
        row == null ? 0 : row.getProgress(),
        m.getCount(),
        RewardResponse.of(m));
  }

  private Student student(Long accountId) {
    return studentRepository
        .findByAccountId(accountId)
        .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
  }
}
