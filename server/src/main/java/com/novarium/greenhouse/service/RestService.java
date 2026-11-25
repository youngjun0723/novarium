package com.novarium.greenhouse.service;

import com.novarium.battle.repository.BattleRepository;
import com.novarium.common.event.GameEvent.Rested;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.greenhouse.config.RestBalance;
import com.novarium.greenhouse.dto.RestDtos.RestInfo;
import com.novarium.greenhouse.dto.RestDtos.RestResponse;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.EnergyRule;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 온실 쉼터 (docs/03 §10). 30초 휴식은 화면 연출이고 서버는 요청 한 번에 회복한다 (2026-11-24 결정).
 *
 * <p>greenhouse 패키지에 둔 이유: 진행 중 전투 확인이 필요한데 student에 두면 student ↔ battle 순환 의존이 생긴다.
 */
@Service
public class RestService {

  private final StudentRepository studentRepository;
  private final BattleRepository battleRepository;
  private final RestBalance rest;
  private final EnergyRule energyRule;
  private final GrowthRule growthRule;
  private final Clock clock;
  private final ApplicationEventPublisher publisher;

  public RestService(
      StudentRepository studentRepository,
      BattleRepository battleRepository,
      RestBalance rest,
      StudentBalance studentBalance,
      GrowthBalance growthBalance,
      Clock clock,
      ApplicationEventPublisher publisher) {
    this.studentRepository = studentRepository;
    this.battleRepository = battleRepository;
    this.rest = rest;
    this.energyRule = studentBalance.energyRule();
    this.growthRule = growthBalance.rule();
    this.clock = clock;
    this.publisher = publisher;
  }

  @Transactional(readOnly = true)
  public RestInfo info(Long accountId) {
    Student student = student(accountId);
    LocalDate today = rest.dayOf(clock.instant());
    return new RestInfo(student.restsLeft(today, rest.dailyLimit()), rest.energyCost());
  }

  /** 쉬기. 전투 중이면 409 (전투가 끝날 때 전투 쪽 HP·MP로 덮어쓰므로 회복이 사라진다) — 다른 확인보다 먼저 */
  @Transactional
  public RestResponse rest(Long accountId) {
    Student student = student(accountId);
    if (battleRepository.findByOngoingStudentId(student.getId()).isPresent()) {
      throw new BusinessException(ErrorCode.BATTLE_ALREADY_ONGOING);
    }
    Instant now = clock.instant();
    LocalDate today = rest.dayOf(now);
    student.rest(today, rest.dailyLimit(), rest.energyCost(), now, energyRule, growthRule);
    // 실제로 쉰 뒤에만 (일일 퀘스트 M7-4a)
    publisher.publishEvent(new Rested(student.getId()));
    return new RestResponse(
        student.getHp(),
        student.getMp(),
        student.energyAt(now, energyRule),
        student.restsLeft(today, rest.dailyLimit()));
  }

  private Student student(Long accountId) {
    return studentRepository
        .findByAccountId(accountId)
        .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
  }
}
