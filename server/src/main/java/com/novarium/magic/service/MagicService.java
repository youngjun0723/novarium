package com.novarium.magic.service;

import com.novarium.battle.domain.SpellDefinition;
import com.novarium.battle.repository.SpellDefinitionRepository;
import com.novarium.common.event.GameEvent.LessonFinished;
import com.novarium.common.event.GameEvent.SpellLearned;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.magic.config.LessonBalance;
import com.novarium.magic.domain.Grade;
import com.novarium.magic.domain.LessonRule;
import com.novarium.magic.domain.LessonSession;
import com.novarium.magic.domain.SpellEligibility;
import com.novarium.magic.domain.SpellEligibility.Reason;
import com.novarium.magic.domain.SpellProgress;
import com.novarium.magic.dto.MagicDtos.LessonResultResponse;
import com.novarium.magic.dto.MagicDtos.LessonStartResponse;
import com.novarium.magic.dto.MagicDtos.SpellResponse;
import com.novarium.magic.repository.LessonSessionRepository;
import com.novarium.magic.repository.SpellProgressRepository;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.EnergyRule;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 강의실 수업 (docs/03 §4.2). 비용은 시작할 때 내고, 결과는 서버가 잰 시간과 클라이언트의 정확도로 서버가 등급을 정한다.
 *
 * <p>치트 방지: 3초 미만 제출 거부, 60초가 지나면 만료, 결과는 수업당 한 번 (+ 동시 제출은 @Version).
 */
@Service
public class MagicService {

  private final StudentRepository studentRepository;
  private final SpellDefinitionRepository spellRepository;
  private final SpellProgressRepository progressRepository;
  private final LessonSessionRepository lessonRepository;
  private final SpellBook spellBook;
  private final LessonRule rule;
  private final EnergyRule energyRule;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public MagicService(
      StudentRepository studentRepository,
      SpellDefinitionRepository spellRepository,
      SpellProgressRepository progressRepository,
      LessonSessionRepository lessonRepository,
      SpellBook spellBook,
      LessonBalance lessonBalance,
      StudentBalance studentBalance,
      Clock clock,
      ApplicationEventPublisher events) {
    this.studentRepository = studentRepository;
    this.spellRepository = spellRepository;
    this.progressRepository = progressRepository;
    this.lessonRepository = lessonRepository;
    this.spellBook = spellBook;
    this.rule = lessonBalance.rule();
    this.energyRule = studentBalance.energyRule();
    this.clock = clock;
    this.events = events;
  }

  /** 마법 목록 + 배울 조건 + 진행도 */
  @Transactional(readOnly = true)
  public List<SpellResponse> spells(Long accountId) {
    Student student = student(accountId);
    // 마법 표와 진행도는 한 번씩만 읽어 함께 쓴다
    List<SpellDefinition> all = spellRepository.findAll(Sort.by("element", "tier"));
    List<SpellProgress> rows = progressRepository.findByStudentId(student.getId());
    Set<String> learned = SpellBook.learnedCodes(student, all, rows);
    Map<String, SpellProgress> progress =
        rows.stream().collect(Collectors.toMap(SpellProgress::getSpellCode, Function.identity()));
    return all.stream()
        .map(spell -> {
          Reason reason = eligibility(spell, student, learned);
          int required = rule.requiredProgress(spell.getTier());
          boolean isLearned = learned.contains(spell.getCode());
          SpellProgress p = progress.get(spell.getCode());
          return new SpellResponse(
              spell.getCode(),
              spell.getName(),
              spell.getElement(),
              spell.getTier(),
              spell.getTarget(),
              spell.getPower(),
              spell.getMpCost(),
              spell.getReqYear(),
              spell.getReqLevel(),
              spell.getReqSpellCode(),
              isLearned ? required : p == null ? 0 : p.getProgress(),
              required,
              isLearned,
              reason == Reason.OK,
              reason == Reason.OK || reason == Reason.ALREADY_LEARNED ? null : reason,
              rule.creditCost(spell.getTier()),
              rule.energyCost());
        })
        .toList();
  }

  /** 수업 시작: 조건 확인 → 진행 중 수업 확인 → 학점·기력 차감 → 시작 시각 기록 */
  @Transactional
  public LessonStartResponse startLesson(Long accountId, String spellCode) {
    Student student = student(accountId);
    SpellDefinition spell =
        spellRepository
            .findById(spellCode)
            .orElseThrow(() -> new BusinessException(ErrorCode.SPELL_NOT_FOUND));
    Reason reason = eligibility(spell, student, spellBook.learnedCodes(student));
    if (reason == Reason.ALREADY_LEARNED) {
      throw new BusinessException(ErrorCode.SPELL_ALREADY_LEARNED);
    }
    if (reason != Reason.OK) {
      throw new BusinessException(ErrorCode.SPELL_NOT_AVAILABLE, Map.of("reason", reason.name()));
    }

    Instant now = clock.instant();
    // 결과를 내지 않은 수업이 아직 유효하면 새로 시작하지 않는다 (비용 이중 차감 방지). 만료된 것은 무시.
    // 새로고침 등으로 수업 번호를 잃었을 수 있으니 그 수업을 알려 줘 이어서 결과를 낼 수 있게 한다
    lessonRepository
        .findFirstByStudentIdAndSubmittedAtIsNullAndStartedAtGreaterThanEqualOrderByStartedAtDesc(
            student.getId(), now.minus(rule.maxTime()))
        .ifPresent(open -> {
          throw new BusinessException(
              ErrorCode.LESSON_IN_PROGRESS,
              Map.of(
                  "lessonId", open.getId(),
                  "spellCode", open.getSpellCode(),
                  "expiresAt", open.getStartedAt().plus(rule.maxTime()).toString()));
        });
    student.spendCredits(rule.creditCost(spell.getTier()));
    student.spendEnergy(rule.energyCost(), now, energyRule);
    LessonSession session =
        lessonRepository.save(LessonSession.start(student.getId(), spell.getCode(), now));
    return new LessonStartResponse(
        session.getId(),
        spell.getCode(),
        now,
        now.plus(rule.maxTime()),
        student.getCredits(),
        student.energyAt(now, energyRule));
  }

  /**
   * 결과 제출. 등급은 서버가 정한다: 정확도(클라이언트) + 시작~제출 시간(서버 시계).
   *
   * <p>거부(너무 빠름·만료)는 상태를 바꾸지 않는다. 비용은 시작할 때 이미 냈으므로 돌려주지 않는다.
   */
  @Transactional
  public LessonResultResponse submit(Long accountId, Long lessonId, double accuracy) {
    Student student = student(accountId);
    // 남의 수업도 '없음'과 같은 404
    LessonSession session =
        lessonRepository
            .findById(lessonId)
            .filter(s -> s.isOwnedBy(student.getId()))
            .orElseThrow(() -> new BusinessException(ErrorCode.LESSON_NOT_FOUND));
    if (session.isSubmitted()) throw new BusinessException(ErrorCode.LESSON_ALREADY_SUBMITTED);

    Instant now = clock.instant();
    Duration elapsed = Duration.between(session.getStartedAt(), now);
    switch (rule.timing(elapsed)) {
      case TOO_FAST -> throw new BusinessException(ErrorCode.LESSON_TOO_FAST);
      case EXPIRED -> throw new BusinessException(ErrorCode.LESSON_EXPIRED);
      case OK -> {}
    }

    SpellDefinition spell = spellRepository.findById(session.getSpellCode()).orElseThrow();
    Grade grade = rule.grade(accuracy, elapsed);
    int gained = rule.gain(grade, spell.getElement() == student.getMainElement());
    session.submit(grade, accuracy, now);
    // 수업 행(@Version)을 먼저 flush: 같은 수업의 동시 제출은 진행도 INSERT보다 먼저 버전 충돌(409)로 걸러진다
    lessonRepository.saveAndFlush(session);

    int required = rule.requiredProgress(spell.getTier());
    SpellProgress progress =
        progressRepository
            .findById(new SpellProgress.Key(student.getId(), spell.getCode()))
            .orElseGet(() ->
                progressRepository.save(SpellProgress.start(student.getId(), spell.getCode())));
    int before = progress.getProgress();
    boolean newlyLearned = progress.add(gained, required, now);
    // 미션 진행도가 같은 트랜잭션에서 오른다 (첫 수업, 다른 원소 배우기)
    events.publishEvent(new LessonFinished(student.getId(), spell.getCode()));
    if (newlyLearned) {
      events.publishEvent(
          new SpellLearned(student.getId(), spell.getCode(), spell.getElement(), spell.getTier()));
    }
    // 필요량에서 잘린 만큼은 빼고, 실제로 오른 양을 알려 준다
    return new LessonResultResponse(
        grade,
        progress.getProgress() - before,
        progress.getProgress(),
        required,
        progress.isLearned(),
        newlyLearned);
  }

  private Reason eligibility(SpellDefinition spell, Student student, Set<String> learned) {
    return SpellEligibility.check(
        spell.requirement(), student.getYear(), student.getLevel(), learned);
  }

  private Student student(Long accountId) {
    return studentRepository
        .findByAccountId(accountId)
        .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
  }
}
