package com.novarium.exam.service;

import com.novarium.battle.service.BattleService;
import com.novarium.battle.service.BattleService.StartResult;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.exam.domain.ExamEligibility;
import com.novarium.exam.domain.ExamEligibility.Reason;
import com.novarium.mission.service.MissionService;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 진급 시험 (docs/03 §5.3). 조건 확인 → 시험 전투 시작을 한 트랜잭션으로.
 *
 * <p>통과 처리는 전투가 맡는다: 시험 전투에서 이기면 BattleService가 ExamPassed를 발행 → 미션 M_EXAM이 보고 가능 → 보고하면 2학년 진급.
 * 전투는 미션을, 미션은 시험을 모른다 (의존은 exam → battle·mission 한 방향).
 */
@Service
public class ExamService {

  static final String EXAM_MISSION = "M_EXAM";

  private final StudentRepository studentRepository;
  private final MissionService missionService;
  private final BattleService battleService;
  private final int firstYearCap;

  public ExamService(
      StudentRepository studentRepository,
      MissionService missionService,
      BattleService battleService,
      GrowthBalance growthBalance) {
    this.studentRepository = studentRepository;
    this.missionService = missionService;
    this.battleService = battleService;
    this.firstYearCap = growthBalance.firstYearCap();
  }

  @Transactional
  public StartResult start(Long accountId) {
    // 진행 중인 시험은 응시 조건과 상관없이 이어 간다 (조건이 바뀌어도 새로고침으로 복구할 수 있게)
    Optional<StartResult> ongoing = battleService.ongoingExam(accountId);
    if (ongoing.isPresent()) return ongoing.get();

    Student student =
        studentRepository
            .findByAccountId(accountId)
            .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
    Reason reason =
        ExamEligibility.check(
            student.getYear(),
            student.getLevel(),
            firstYearCap,
            missionService.status(student.getId(), EXAM_MISSION));
    if (reason != Reason.OK) {
      throw new BusinessException(ErrorCode.EXAM_NOT_AVAILABLE, Map.of("reason", reason.name()));
    }
    return battleService.startExam(accountId);
  }
}
