package com.novarium.student.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** 기력 자연 회복: 5분마다 +1, 최대 100. 저장된 값 + 경과 시간으로 계산한다 (docs/03-시스템설계.md §1). */
class StudentTest {

  static final Instant T0 = Instant.parse("2026-11-20T03:00:00Z");
  static final EnergyRule RULE = new EnergyRule(100, Duration.ofMinutes(5));

  static Student studentWithEnergy(int energy) {
    return Student.create(
        1L, "루미", Element.FIRE, new Appearance(0, 1, 2), 100, energy, T0, GrowthRule.defaults(), 3);
  }

  @Nested
  class 조회_시점_기력 {

    @Test
    void 시간이_안_지났으면_그대로() {
      assertThat(studentWithEnergy(40).energyAt(T0, RULE)).isEqualTo(40);
    }

    @Test
    void 회복_간격_직전까지는_오르지_않는다() {
      assertThat(studentWithEnergy(40).energyAt(T0.plus(Duration.ofSeconds(299)), RULE))
          .isEqualTo(40);
    }

    @Test
    void 회복_간격마다_1씩_오른다() {
      Student s = studentWithEnergy(40);
      assertThat(s.energyAt(T0.plus(Duration.ofMinutes(5)), RULE)).isEqualTo(41);
      assertThat(s.energyAt(T0.plus(Duration.ofMinutes(12)), RULE)).isEqualTo(42);
    }

    @Test
    void 최대치를_넘지_않는다() {
      assertThat(studentWithEnergy(40).energyAt(T0.plus(Duration.ofHours(10)), RULE))
          .isEqualTo(100);
    }

    @Test
    void 저장_시각보다_이른_시각이면_그대로_둔다() {
      assertThat(studentWithEnergy(40).energyAt(T0.minusSeconds(60), RULE)).isEqualTo(40);
    }
  }

  @Nested
  class 다음_회복_시각 {

    @Test
    void 다음_틱_시각을_알려_준다() {
      assertThat(studentWithEnergy(40).nextEnergyAt(T0.plus(Duration.ofMinutes(12)), RULE))
          .isEqualTo(T0.plus(Duration.ofMinutes(15)));
    }

    @Test
    void 서버_시계가_뒤로_가도_다음_회복은_회복_간격_1회_이내() {
      Student s = studentWithEnergy(40);
      Instant earlier = T0.minus(Duration.ofMinutes(10));

      assertThat(s.nextEnergyAt(earlier, RULE)).isEqualTo(earlier.plus(Duration.ofMinutes(5)));
    }

    @Test
    void 가득_찼으면_null() {
      assertThat(studentWithEnergy(100).nextEnergyAt(T0, RULE)).isNull();
      assertThat(studentWithEnergy(99).nextEnergyAt(T0.plus(Duration.ofMinutes(5)), RULE)).isNull();
    }
  }

  @Nested
  class 회복_반영 {

    @Test
    void 반영해도_다음_틱까지_남은_시간은_이월된다() {
      Student s = studentWithEnergy(40);

      s.regenerateEnergy(T0.plus(Duration.ofMinutes(12)), RULE);

      assertThat(s.getEnergy()).isEqualTo(42);
      assertThat(s.getEnergyUpdatedAt()).isEqualTo(T0.plus(Duration.ofMinutes(10)));
      // 12분 시점에 반영했어도 15분에 다음 1이 오른다 (2분이 버려지지 않음)
      assertThat(s.energyAt(T0.plus(Duration.ofMinutes(15)), RULE)).isEqualTo(43);
    }

    @Test
    void 가득_차면_기준_시각을_지금으로_옮긴다() {
      Student s = studentWithEnergy(98);
      Instant later = T0.plus(Duration.ofHours(1));

      s.regenerateEnergy(later, RULE);

      assertThat(s.getEnergy()).isEqualTo(100);
      // 가득 찬 동안 쌓인 시간이 나중에 기력을 쓴 직후 '공짜 회복'으로 튀어나오지 않게
      assertThat(s.getEnergyUpdatedAt()).isEqualTo(later);
    }
  }

  @Nested
  class 쉼터_휴식 {

    static final GrowthRule GROWTH = GrowthRule.defaults();
    static final java.time.LocalDate TODAY = java.time.LocalDate.of(2026, 11, 20);

    Student hurt() {
      Student s = studentWithEnergy(100);
      s.setHpMp(10, 1, GROWTH);
      return s;
    }

    @Test
    void 기력_10을_쓰고_HP_MP를_가득_채운다() {
      Student s = hurt();
      s.rest(TODAY, 5, 10, T0, RULE, GROWTH);
      assertThat(s.getHp()).isEqualTo(s.stats(GROWTH).maxHp());
      assertThat(s.getMp()).isEqualTo(s.stats(GROWTH).maxMp());
      assertThat(s.energyAt(T0, RULE)).isEqualTo(90);
      assertThat(s.restsLeft(TODAY, 5)).isEqualTo(4);
    }

    @Test
    void 하루_5번까지이고_다음_날이면_다시_5번() {
      Student s = studentWithEnergy(100);
      for (int i = 0; i < 5; i++) {
        s.setHpMp(1, 1, GROWTH);
        s.rest(TODAY, 5, 10, T0, RULE, GROWTH);
      }
      s.setHpMp(1, 1, GROWTH);
      org.assertj.core.api.Assertions.assertThatThrownBy(
              () -> s.rest(TODAY, 5, 10, T0, RULE, GROWTH))
          .isInstanceOf(com.novarium.common.exception.BusinessException.class)
          .extracting("errorCode")
          .isEqualTo(com.novarium.common.exception.ErrorCode.REST_DAILY_LIMIT);
      assertThat(s.restsLeft(TODAY.plusDays(1), 5)).isEqualTo(5);
    }

    @Test
    void 가득_차_있으면_기력을_쓰지_않고_거절한다() {
      Student s = studentWithEnergy(100); // 새 학생은 가득
      org.assertj.core.api.Assertions.assertThatThrownBy(
              () -> s.rest(TODAY, 5, 10, T0, RULE, GROWTH))
          .extracting("errorCode")
          .isEqualTo(com.novarium.common.exception.ErrorCode.REST_NOT_NEEDED);
      assertThat(s.energyAt(T0, RULE)).isEqualTo(100);
      assertThat(s.restsLeft(TODAY, 5)).isEqualTo(5);
    }

    @Test
    void 기력이_모자라면_아무것도_바뀌지_않는다() {
      Student s = studentWithEnergy(9);
      s.setHpMp(1, 1, GROWTH);
      org.assertj.core.api.Assertions.assertThatThrownBy(
              () -> s.rest(TODAY, 5, 10, T0, RULE, GROWTH))
          .extracting("errorCode")
          .isEqualTo(com.novarium.common.exception.ErrorCode.NOT_ENOUGH_ENERGY);
      assertThat(s.getHp()).isEqualTo(1);
      assertThat(s.restsLeft(TODAY, 5)).isEqualTo(5);
    }
  }

  @Nested
  class 기력과_학점_쓰기 {

    @Test
    void 회복분을_먼저_반영하고_뺀다() {
      Student s = studentWithEnergy(40); // 12분 뒤면 42

      s.spendEnergy(15, T0.plus(Duration.ofMinutes(12)), RULE);

      assertThat(s.getEnergy()).isEqualTo(27);
      // 남은 2분은 이월돼 15분에 다시 +1
      assertThat(s.energyAt(T0.plus(Duration.ofMinutes(15)), RULE)).isEqualTo(28);
    }

    @Test
    void 가득_찬_상태에서_쓰면_그때부터_회복이_시작된다() {
      Student s = studentWithEnergy(100);
      Instant later = T0.plus(Duration.ofHours(3));

      s.spendEnergy(15, later, RULE);

      assertThat(s.getEnergy()).isEqualTo(85);
      assertThat(s.energyAt(later.plus(Duration.ofMinutes(5)), RULE)).isEqualTo(86);
    }

    @Test
    void 기력이_모자라면_거부하고_그대로() {
      Student s = studentWithEnergy(10);

      org.assertj.core.api.Assertions.assertThatThrownBy(() -> s.spendEnergy(15, T0, RULE))
          .isInstanceOf(com.novarium.common.exception.BusinessException.class)
          .extracting("errorCode")
          .isEqualTo(com.novarium.common.exception.ErrorCode.NOT_ENOUGH_ENERGY);
      assertThat(s.getEnergy()).isEqualTo(10);
    }

    @Test
    void 학점이_모자라면_거부() {
      Student s = studentWithEnergy(100); // 학점 3

      s.spendCredits(2);
      assertThat(s.getCredits()).isEqualTo(1);
      org.assertj.core.api.Assertions.assertThatThrownBy(() -> s.spendCredits(2))
          .isInstanceOf(com.novarium.common.exception.BusinessException.class)
          .extracting("errorCode")
          .isEqualTo(com.novarium.common.exception.ErrorCode.NOT_ENOUGH_CREDITS);
      assertThat(s.getCredits()).isEqualTo(1);
    }

    @Test
    void 학점을_얻으면_DB_상한_999에서_자른다() {
      Student s = studentWithEnergy(100); // 학점 3

      s.gainCredits(5);
      assertThat(s.getCredits()).isEqualTo(8);
      s.gainCredits(Integer.MAX_VALUE);
      assertThat(s.getCredits()).isEqualTo(Student.MAX_CREDITS);
      org.assertj.core.api.Assertions.assertThatThrownBy(() -> s.gainCredits(-1))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }
}
