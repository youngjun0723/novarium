package com.novarium.magic.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 수업 규칙 (docs/03-시스템설계.md §4.2). 시간은 서버가 잰 시작~제출 간격이다 */
class LessonRuleTest {

  static final LessonRule RULE = LessonRule.defaults();

  @ParameterizedTest(name = "정확도 {0}, {1}ms → {2}")
  @CsvSource({
    "0.9,    10000, S",
    "1.0,     3000, S",
    "0.9,    10001, A", // S는 10초 이하
    "0.8999,  5000, A",
    "0.75,    5000, A",
    "0.7499,  5000, B",
    "0.5,    59000, B",
    "0.4999,  5000, C",
    "0.0,     5000, C"
  })
  void 등급_경계(double accuracy, long millis, Grade expected) {
    assertThat(RULE.grade(accuracy, Duration.ofMillis(millis))).isEqualTo(expected);
  }

  @ParameterizedTest(name = "{0}, 주 원소 {1} → +{2}")
  @CsvSource({
    "S, false, 3",
    "A, false, 2",
    "B, false, 1",
    "C, false, 0",
    "S, true, 4",
    "B, true, 2",
    "C, true, 0" // C는 주 원소여도 0 (비용만 소모)
  })
  void 진행도_증가량과_주_원소_보너스(Grade grade, boolean mainElement, int gain) {
    assertThat(RULE.gain(grade, mainElement)).isEqualTo(gain);
  }

  @Test
  void 단계별_비용과_필요_진행도() {
    assertThat(List.of(RULE.creditCost(1), RULE.creditCost(2), RULE.creditCost(3)))
        .containsExactly(1, 2, 3);
    assertThat(
            List.of(RULE.requiredProgress(1), RULE.requiredProgress(2), RULE.requiredProgress(3)))
        .containsExactly(4, 8, 12);
    assertThat(RULE.energyCost()).isEqualTo(15);
  }

  @ParameterizedTest(name = "{0}ms → {1}")
  @CsvSource({"0, TOO_FAST", "2999, TOO_FAST", "3000, OK", "60000, OK", "60001, EXPIRED"})
  void 제출_시간은_3초_이상_60초_이하(long millis, LessonRule.Timing expected) {
    assertThat(RULE.timing(Duration.ofMillis(millis))).isEqualTo(expected);
  }

  @Test
  void 잘못된_규칙은_만들_수_없다() {
    assertThatThrownBy(() ->
            new LessonRule(
                15,
                List.of(1, 2),
                List.of(4, 8, 12),
                0.9,
                Duration.ofSeconds(10),
                0.75,
                0.5,
                3,
                2,
                1,
                1,
                Duration.ofSeconds(3),
                Duration.ofSeconds(60)))
        .as("단계 수가 다름")
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new LessonRule(
                15,
                List.of(1, 2, 3),
                List.of(4, 8, 12),
                0.5,
                Duration.ofSeconds(10),
                0.75,
                0.9,
                3,
                2,
                1,
                1,
                Duration.ofSeconds(3),
                Duration.ofSeconds(60)))
        .as("등급 경계 순서가 뒤집힘")
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new LessonRule(
                15,
                List.of(0, 2, 3),
                List.of(4, 8, 12),
                0.9,
                Duration.ofSeconds(10),
                0.75,
                0.5,
                3,
                2,
                1,
                1,
                Duration.ofSeconds(3),
                Duration.ofSeconds(60)))
        .as("비용 0 (동시 시작을 @Version으로 막을 수 없음)")
        .isInstanceOf(IllegalArgumentException.class);
  }
}
