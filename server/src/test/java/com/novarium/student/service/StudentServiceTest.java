package com.novarium.student.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.item.repository.ItemRepository;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.Appearance;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.StatBlock;
import com.novarium.student.domain.Student;
import com.novarium.student.dto.AppearanceDto;
import com.novarium.student.dto.CreateStudentRequest;
import com.novarium.student.dto.StudentResponse;
import com.novarium.student.repository.StudentRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

  static final Instant NOW = Instant.parse("2026-11-20T03:00:00Z");
  static final StudentBalance BALANCE =
      new StudentBalance(
          100, 999_999, 100, 100, Duration.ofMinutes(5), List.of(Element.FIRE, Element.FROST));

  static final GrowthRule RULE = GrowthRule.defaults();
  static final GrowthBalance GROWTH =
      new GrowthBalance(
          RULE.base(),
          RULE.perLevel(),
          RULE.elementBonus(),
          RULE.expBase(),
          RULE.expExponent(),
          RULE.levelCap(),
          RULE.firstYearCap(),
          3);

  @Mock StudentRepository studentRepository;
  @Mock ItemRepository itemRepository;

  StudentService service;

  @BeforeEach
  void setUp() {
    service =
        new StudentService(
            studentRepository, BALANCE, GROWTH, Clock.fixed(NOW, ZoneOffset.UTC), itemRepository);
  }

  CreateStudentRequest request(Element element) {
    return new CreateStudentRequest("루미", element, new AppearanceDto(0, 3, 7));
  }

  void assertErrorCode(Runnable action, ErrorCode expected) {
    assertThatThrownBy(action::run)
        .isInstanceOf(BusinessException.class)
        .extracting("errorCode")
        .isEqualTo(expected);
  }

  @Test
  void 생성하면_별가루_100_기력_100으로_시작한다() {
    given(studentRepository.existsByAccountId(7L)).willReturn(false);
    given(studentRepository.saveAndFlush(any(Student.class)))
        .willAnswer(inv -> {
          Student s = inv.getArgument(0);
          ReflectionTestUtils.setField(s, "id", 1L);
          return s;
        });

    StudentResponse response = service.create(7L, request(Element.FROST));

    assertThat(response.id()).isEqualTo(1L);
    assertThat(response.name()).isEqualTo("루미");
    assertThat(response.mainElement()).isEqualTo(Element.FROST);
    assertThat(response.stardust()).isEqualTo(100);
    assertThat(response.energy()).isEqualTo(100);
    assertThat(response.maxEnergy()).isEqualTo(100);
    assertThat(response.nextEnergyAt()).isNull();
    assertThat(response.appearance()).isEqualTo(new AppearanceDto(0, 3, 7));
    // 성장: Lv1, 1학년, 학점 3, HP·MP 가득
    assertThat(response.level()).isEqualTo(1);
    assertThat(response.expToNext()).isEqualTo(20);
    assertThat(response.year()).isEqualTo(1);
    assertThat(response.credits()).isEqualTo(3);
    assertThat(response.stats()).isEqualTo(new StatBlock(60, 20, 8, 10, 6, 10));
    assertThat(response.hp()).isEqualTo(60);
    assertThat(response.mp()).isEqualTo(20);
  }

  @Test
  void 계정당_한_명이라_이미_있으면_STUDENT_ALREADY_EXISTS() {
    given(studentRepository.existsByAccountId(7L)).willReturn(true);

    assertErrorCode(
        () -> service.create(7L, request(Element.FIRE)), ErrorCode.STUDENT_ALREADY_EXISTS);
    verify(studentRepository, never()).saveAndFlush(any());
  }

  @Test
  void 동시에_두_번_만들어_유니크_제약에_걸려도_STUDENT_ALREADY_EXISTS() {
    given(studentRepository.existsByAccountId(7L)).willReturn(false);
    given(studentRepository.saveAndFlush(any(Student.class)))
        .willThrow(new DataIntegrityViolationException("uk_student_account"));

    assertErrorCode(
        () -> service.create(7L, request(Element.FIRE)), ErrorCode.STUDENT_ALREADY_EXISTS);
  }

  @Test
  void 다른_제약_위반은_409로_숨기지_않고_그대로_올린다() {
    // 예: 토큰의 계정이 삭제돼 FK 위반 → "이미 있음"이 아니라 서버 오류로 드러나야 한다
    given(studentRepository.existsByAccountId(7L)).willReturn(false);
    given(studentRepository.saveAndFlush(any(Student.class)))
        .willThrow(new DataIntegrityViolationException("fk_student_account"));

    assertThatThrownBy(() -> service.create(7L, request(Element.FIRE)))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void MVP에서_고를_수_없는_원소면_VALIDATION_FAILED() {
    assertErrorCode(() -> service.create(7L, request(Element.NATURE)), ErrorCode.VALIDATION_FAILED);
    verify(studentRepository, never()).saveAndFlush(any());
  }

  @Test
  void 내_정보의_기력은_조회_시점_기준으로_계산한다() {
    // 12분 전에 기력 40이었던 학생 → 지금 42, 다음 회복은 3분 뒤
    Student student =
        Student.create(
            7L,
            "루미",
            Element.FIRE,
            new Appearance(0, 0, 0),
            250,
            40,
            NOW.minus(Duration.ofMinutes(12)),
            RULE,
            3);
    ReflectionTestUtils.setField(student, "id", 1L);
    given(studentRepository.findByAccountId(7L)).willReturn(Optional.of(student));

    StudentResponse response = service.getMine(7L);

    assertThat(response.energy()).isEqualTo(42);
    assertThat(response.nextEnergyAt()).isEqualTo(NOW.plus(Duration.ofMinutes(3)));
    assertThat(response.stardust()).isEqualTo(250);
  }

  @Test
  void 학생이_없으면_STUDENT_NOT_FOUND() {
    given(studentRepository.findByAccountId(7L)).willReturn(Optional.empty());

    assertErrorCode(() -> service.getMine(7L), ErrorCode.STUDENT_NOT_FOUND);
  }
}
