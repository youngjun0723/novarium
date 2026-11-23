package com.novarium.student.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** 레벨·경험치·능력치 (docs/03-시스템설계.md §1.2, §5.1). */
class GrowthTest {

  static final GrowthRule RULE = GrowthRule.defaults();
  static final Instant T0 = Instant.parse("2026-11-20T03:00:00Z");

  static Student student(Element element) {
    return Student.create(1L, "루미", element, new Appearance(0, 0, 0), 100, 100, T0, RULE, 3);
  }

  @Nested
  class 경험치_곡선 {

    @Test
    void 다음_레벨까지_필요_경험치는_20_곱하기_L의_1점5제곱_내림() {
      assertThat(RULE.expToNext(1)).isEqualTo(20);
      assertThat(RULE.expToNext(2)).isEqualTo(56);
      assertThat(RULE.expToNext(5)).isEqualTo(223);
      assertThat(RULE.expToNext(9)).isEqualTo(540);
    }
  }

  @Nested
  class 능력치 {

    @Test
    void Lv1은_원소와_관계없이_기본값() {
      StatBlock fire = RULE.stats(1, Element.FIRE, 0);
      assertThat(fire).isEqualTo(new StatBlock(60, 20, 8, 10, 6, 10));
      assertThat(RULE.stats(1, Element.FROST, 0)).isEqualTo(fire);
    }

    @Test
    void 레벨당_성장과_주_원소_보너스() {
      // Lv5 = 4번 성장. 불: mp·mag +1, 서리: hp +2·def +1
      assertThat(RULE.stats(5, Element.FIRE, 0)).isEqualTo(new StatBlock(92, 36, 16, 22, 10, 14));
      assertThat(RULE.stats(5, Element.FROST, 0)).isEqualTo(new StatBlock(100, 32, 16, 18, 14, 14));
    }

    @Test
    void 장비_마력은_mag에_더한다() {
      assertThat(RULE.stats(1, Element.FIRE, 3).mag()).isEqualTo(13);
    }
  }

  @Nested
  class 경험치_획득 {

    @Test
    void 처음엔_Lv1_체력_마력_가득() {
      Student s = student(Element.FIRE);
      assertThat(s.getLevel()).isEqualTo(1);
      assertThat(s.getHp()).isEqualTo(60);
      assertThat(s.getMp()).isEqualTo(20);
      assertThat(s.getCredits()).isEqualTo(3);
      assertThat(s.getYear()).isEqualTo(1);
    }

    @Test
    void 한_번에_여러_레벨이_오르고_남은_경험치는_이월된다() {
      Student s = student(Element.FIRE);

      int gained = s.gainExp(80, RULE); // 20 → Lv2 (60 남음), 56 → Lv3 (4 남음)

      assertThat(gained).isEqualTo(2);
      assertThat(s.getLevel()).isEqualTo(3);
      assertThat(s.getExp()).isEqualTo(4);
    }

    @Test
    void 레벨업하면_HP_MP가_새_최대치로_가득_찬다() {
      Student s = student(Element.FROST);
      s.changeHpMp(-50, -15, RULE);

      s.gainExp(20, RULE);

      StatBlock lv2 = RULE.stats(2, Element.FROST, 0);
      assertThat(s.getHp()).isEqualTo(lv2.maxHp());
      assertThat(s.getMp()).isEqualTo(lv2.maxMp());
    }

    @Test
    void 레벨업이_없으면_회복도_없다() {
      Student s = student(Element.FIRE);
      s.changeHpMp(-30, 0, RULE);

      assertThat(s.gainExp(5, RULE)).isZero();
      assertThat(s.getHp()).isEqualTo(30);
    }

    @Test
    void 일학년은_Lv10에서_멈추고_경험치만_쌓인다() {
      Student s = student(Element.FIRE);

      s.gainExp(100_000, RULE);

      assertThat(s.getLevel()).isEqualTo(10);
      assertThat(s.getExp()).isGreaterThan(RULE.expToNext(10));
    }

    @Test
    void 진급하면_쌓인_경험치로_바로_오르고_전체_상한은_Lv15() {
      Student s = student(Element.FIRE);
      s.gainExp(100_000, RULE);

      s.promote(RULE);

      assertThat(s.getYear()).isEqualTo(2);
      assertThat(s.getLevel()).isEqualTo(15);
    }
  }

  @Nested
  class 경계 {

    @Test
    void 상한에서_경험치가_계속_쌓여도_int_범위를_넘지_않는다() {
      Student s = student(Element.FIRE);
      s.gainExp(Integer.MAX_VALUE, RULE);
      s.gainExp(Integer.MAX_VALUE, RULE);
      assertThat(s.getExp()).isPositive().isLessThanOrEqualTo(Student.MAX_STORED_EXP);
    }

    @Test
    void 레벨_상한이_DB_상한을_넘는_설정은_시작할_때_거부한다() {
      assertThatThrownBy(() ->
              new com.novarium.student.config.GrowthBalance(
                  RULE.base(), RULE.perLevel(), RULE.elementBonus(), 20, 1.5, 20, 10, 3))
          .isInstanceOf(IllegalStateException.class);
      assertThatThrownBy(() ->
              new com.novarium.student.config.GrowthBalance(
                  RULE.base(), RULE.perLevel(), RULE.elementBonus(), 20, 1.5, 15, 16, 3))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Nested
  class HP_MP_변화 {

    @Test
    void 영과_최대치_사이로_자른다() {
      Student s = student(Element.FIRE);
      s.changeHpMp(-999, -999, RULE);
      assertThat(s.getHp()).isZero();
      assertThat(s.getMp()).isZero();
      s.changeHpMp(999, 999, RULE);
      assertThat(s.getHp()).isEqualTo(60);
      assertThat(s.getMp()).isEqualTo(20);
    }

    @Test
    void 전투가_끝나면_남은_HP_MP를_그대로_저장한다_범위는_자른다() {
      Student s = student(Element.FIRE);
      s.setHpMp(17, 4, RULE);
      assertThat(s.getHp()).isEqualTo(17);
      assertThat(s.getMp()).isEqualTo(4);
      s.setHpMp(999, -5, RULE);
      assertThat(s.getHp()).isEqualTo(60);
      assertThat(s.getMp()).isZero();
    }
  }

  @Nested
  class 별가루 {

    @Test
    void 얻으면_더하고_상한에서_자른다() {
      Student s = student(Element.FIRE); // 100
      s.gainStardust(25, 999_999);
      assertThat(s.getStardust()).isEqualTo(125);
      s.gainStardust(Integer.MAX_VALUE, 999_999);
      assertThat(s.getStardust()).isEqualTo(999_999);
    }

    @Test
    void 음수는_거부() {
      assertThatThrownBy(() -> student(Element.FIRE).gainStardust(-1, 999_999))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }
}
