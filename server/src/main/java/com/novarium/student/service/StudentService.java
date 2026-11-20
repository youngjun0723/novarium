package com.novarium.student.service;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.DataIntegrity;
import com.novarium.common.exception.ErrorCode;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.EnergyRule;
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
  private final Clock clock;

  public StudentService(StudentRepository studentRepository, StudentBalance balance, Clock clock) {
    this.studentRepository = studentRepository;
    this.balance = balance;
    this.clock = clock;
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
    try {
      // 동시 요청은 existsByAccountId를 둘 다 통과할 수 있다 → account_id 유니크 제약이 최종 방어선
      Student student =
          studentRepository.saveAndFlush(
              Student.create(
                  accountId,
                  request.name(),
                  request.mainElement(),
                  request.appearance().toDomain(),
                  balance.initialStardust(),
                  balance.initialEnergy(),
                  now));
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
        student.nextEnergyAt(now, rule));
  }
}
