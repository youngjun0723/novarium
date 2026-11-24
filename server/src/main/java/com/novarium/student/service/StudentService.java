package com.novarium.student.service;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.DataIntegrity;
import com.novarium.common.exception.ErrorCode;
import com.novarium.item.domain.Item;
import com.novarium.item.repository.ItemRepository;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.EnergyRule;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.Student;
import com.novarium.student.dto.AppearanceDto;
import com.novarium.student.dto.CreateStudentRequest;
import com.novarium.student.dto.StudentResponse;
import com.novarium.student.repository.StudentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 학생 생성·조회. 학생은 항상 토큰의 계정 id로 찾으므로 남의 학생에 접근할 길이 없다. */
@Service
public class StudentService {

  private final StudentRepository studentRepository;
  private final StudentBalance balance;
  private final GrowthBalance growth;

  /** 시작할 때 한 번만 만든다 (잘못된 설정이면 빈 생성 = 서버 시작 단계에서 실패) */
  private final GrowthRule growthRule;

  private final Clock clock;
  private final ItemRepository itemRepository;

  public StudentService(
      StudentRepository studentRepository,
      StudentBalance balance,
      GrowthBalance growth,
      Clock clock,
      ItemRepository itemRepository) {
    this.studentRepository = studentRepository;
    this.balance = balance;
    this.growth = growth;
    this.growthRule = growth.rule();
    this.clock = clock;
    this.itemRepository = itemRepository;
  }

  @Transactional
  public StudentResponse create(Long accountId, CreateStudentRequest request) {
    if (!balance.selectableElements().contains(request.mainElement())) {
      throw new BusinessException(
          ErrorCode.VALIDATION_FAILED,
          Map.of("mainElement", "지금 고를 수 있는 원소: " + balance.selectableElements()));
    }
    if (studentRepository.existsByAccountId(accountId)) {
      throw new BusinessException(ErrorCode.STUDENT_ALREADY_EXISTS);
    }
    Instant now = clock.instant();
    Student created =
        Student.create(
            accountId,
            request.name(),
            request.mainElement(),
            request.appearance().toDomain(),
            balance.initialStardust(),
            balance.initialEnergy(),
            now,
            growthRule,
            growth.initialCredits());
    try {
      // 동시 요청은 existsByAccountId를 둘 다 통과할 수 있다 → account_id 유니크 제약이 최종 방어선
      Student student = studentRepository.saveAndFlush(created);
      return toResponse(student, now);
    } catch (DataIntegrityViolationException e) {
      if (DataIntegrity.violates(e, "uk_student_account")) {
        throw new BusinessException(ErrorCode.STUDENT_ALREADY_EXISTS);
      }
      throw e; // FK·CHECK 위반은 진짜 서버 오류 → 500으로 드러나고 로그에 남는다
    }
  }

  @Transactional(readOnly = true)
  public StudentResponse getMine(Long accountId) {
    Student student =
        studentRepository
            .findByAccountId(accountId)
            .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
    return toResponse(student, clock.instant());
  }

  private StudentResponse toResponse(Student student, Instant now) {
    EnergyRule rule = balance.energyRule();
    return new StudentResponse(
        student.getId(),
        student.getName(),
        student.getMainElement(),
        AppearanceDto.from(student.getAppearance()),
        student.getStardust(),
        student.energyAt(now, rule),
        rule.max(),
        student.nextEnergyAt(now, rule),
        student.getLevel(),
        student.getExp(),
        // 레벨 상한(1학년 Lv10, 전체 Lv15)이면 다음 레벨이 없으므로 null
        student.getLevel() >= growthRule.levelCapFor(student.getYear())
            ? null
            : growthRule.expToNext(student.getLevel()),
        student.getYear(),
        student.getCredits(),
        student.getHp(),
        student.getMp(),
        student.stats(growthRule, staffMag(student)),
        student.getStaffItemCode());
  }

  /** 장착한 지팡이의 마력 (없으면 0) */
  private int staffMag(Student student) {
    String code = student.getStaffItemCode();
    return code == null ? 0 : itemRepository.findById(code).map(Item::getMagBonus).orElse(0);
  }
}
