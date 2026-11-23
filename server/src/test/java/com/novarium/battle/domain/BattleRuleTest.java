package com.novarium.battle.domain;

import static com.novarium.student.domain.Element.FIRE;
import static com.novarium.student.domain.Element.FROST;
import static com.novarium.student.domain.Element.NATURE;
import static com.novarium.student.domain.Element.STORM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novarium.student.domain.Element;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** docs/03-시스템설계.md §2.3 도망, §2.4 상성표 */
class BattleRuleTest {

  static final BattleRule RULE = BattleRule.defaults();

  @ParameterizedTest(name = "{0} → {1} = {2}%")
  @CsvSource({
    "FIRE, FROST, 150",
    "FROST, FIRE, 150",
    "NATURE, STORM, 150",
    "STORM, NATURE, 150",
    "FIRE, FIRE, 50",
    "FROST, FROST, 50",
    "FIRE, NATURE, 100",
    "FROST, STORM, 100",
    "STORM, FIRE, 100"
  })
  void 상성_배율(Element attack, Element defense, int pct) {
    assertThat(RULE.elementPct(attack, defense)).isEqualTo(pct);
  }

  @Test
  void 무속성_공격이나_무속성_대상은_100() {
    assertThat(RULE.elementPct(null, FROST)).isEqualTo(100);
    assertThat(RULE.elementPct(FIRE, null)).isEqualTo(100);
  }

  @Test
  void 모든_원소는_정확히_하나의_약점_쌍을_가진다() {
    for (Element e : Element.values()) {
      assertThat(BattleRule.opposite(BattleRule.opposite(e))).isEqualTo(e);
      assertThat(BattleRule.opposite(e)).isNotEqualTo(e);
    }
    assertThat(BattleRule.opposite(NATURE)).isEqualTo(STORM);
  }

  @ParameterizedTest(name = "아군 합 {0}/{1}명 vs 적 합 {2}/{3}마리 → {4}%")
  @CsvSource({
    "10, 1, 10, 1, 50",
    "15, 1, 10, 1, 60",
    "21, 2, 10, 1, 51", // 평균 10.5
    "30, 1, 10, 1, 90", // 50 + 40 = 90: 상한 그대로
    "31, 1, 10, 1, 90", // 92 → 90으로 자름
    "10, 1, 30, 1, 10", // 50 - 40 = 10: 하한 그대로
    "10, 1, 31, 1, 10", // 8 → 10으로 자름
    "100, 10, 99, 10, 50", // 평균 차 0.1 → 50.2 → 내림 50
    "99, 10, 100, 10, 49", // 평균 차 -0.1 → 49.8 → 내림 49 (음수도 아래로)
    "7, 3, 4, 3, 52" // 평균 7/3 − 4/3 = 정확히 1 → 52 (double이면 51이 될 수 있는 경우)
  })
  void 도망_성공률은_정수로_계산해_10에서_90으로_자른다(
      int allySum, int allyCount, int enemySum, int enemyCount, int pct) {
    assertThat(RULE.fleeChancePct(allySum, allyCount, enemySum, enemyCount)).isEqualTo(pct);
  }

  @Test
  void 잘못된_규칙은_만들_수_없다() {
    assertThatThrownBy(
            () -> new BattleRule(100, 100, 50, 50, 150, 50, 90, 110, 50, 2, 10, 90, 120, 33))
        .as("시작 게이지가 가득 참과 같으면 시작하자마자 전원 행동")
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new BattleRule(100, 30, 50, 50, 150, 50, 110, 90, 50, 2, 10, 90, 120, 33))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new BattleRule(100, 30, 50, 50, 150, 50, 90, 110, 50, 2, 90, 10, 120, 33))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
