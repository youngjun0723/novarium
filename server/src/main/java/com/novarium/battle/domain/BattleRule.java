package com.novarium.battle.domain;

import com.novarium.student.domain.Element;

/**
 * 전투 수치 (docs/03-시스템설계.md §2). 배율·확률은 정수 퍼센트로 다뤄 같은 입력이면 어디서나 같은 결과가 나오게 한다.
 *
 * @param gaugeFull 행동 게이지 가득 참
 * @param startGaugeMax 시작 게이지 난수 상한 (0 이상 이 값 이하)
 * @param waitGauge 대기 후 다시 시작하는 게이지
 * @param waitDamagePct 대기 중 받는 피해 비율
 * @param strongPct 약점 상성 배율
 * @param weakPct 같은 원소 배율
 * @param randomMinPct 피해 난수 하한
 * @param randomMaxPct 피해 난수 상한
 * @param fleeBasePct 도망 기본 성공률
 * @param fleePerSpdPct 평균 spd 차이 1당 성공률
 * @param fleeMinPct 도망 성공률 하한
 * @param fleeMaxPct 도망 성공률 상한
 * @param mainElementPowerPct 학생 주 원소 마법 위력 비율
 * @param monsterSpellChancePct 몬스터가 마법을 고를 확률
 */
public record BattleRule(
    int gaugeFull,
    int startGaugeMax,
    int waitGauge,
    int waitDamagePct,
    int strongPct,
    int weakPct,
    int randomMinPct,
    int randomMaxPct,
    int fleeBasePct,
    int fleePerSpdPct,
    int fleeMinPct,
    int fleeMaxPct,
    int mainElementPowerPct,
    int monsterSpellChancePct) {

  public BattleRule {
    boolean valid =
        gaugeFull >= 1
            && startGaugeMax >= 0
            && startGaugeMax < gaugeFull
            && waitGauge >= 0
            && waitGauge < gaugeFull
            && isPct(waitDamagePct)
            && weakPct >= 0
            && strongPct >= weakPct
            && randomMinPct >= 1
            && randomMaxPct >= randomMinPct
            && fleePerSpdPct >= 0
            && isPct(fleeMinPct)
            && isPct(fleeMaxPct)
            && fleeMinPct <= fleeMaxPct
            && mainElementPowerPct >= 100
            && isPct(monsterSpellChancePct);
    if (!valid) throw new IllegalArgumentException("전투 규칙이 올바르지 않습니다");
  }

  private static boolean isPct(int v) {
    return v >= 0 && v <= 100;
  }

  /** docs/03 §2 기본값 */
  public static BattleRule defaults() {
    return new BattleRule(100, 30, 50, 50, 150, 50, 90, 110, 50, 2, 10, 90, 120, 33);
  }

  /** 공격 원소 → 방어 원소 배율(%). 무속성(null)은 100. 불↔서리·자연↔번개는 서로 약점, 같은 원소는 반감 */
  public int elementPct(Element attack, Element defense) {
    if (attack == null || defense == null) return 100;
    if (attack == defense) return weakPct;
    if (opposite(attack) == defense) return strongPct;
    return 100;
  }

  static Element opposite(Element e) {
    return switch (e) {
      case FIRE -> Element.FROST;
      case FROST -> Element.FIRE;
      case NATURE -> Element.STORM;
      case STORM -> Element.NATURE;
    };
  }

  /**
   * 도망 성공률(%) = 기본 + (아군 평균 spd − 적 평균 spd) × spd당, 내림 후 [하한, 상한]으로 자른다.
   *
   * <p>평균을 double로 빼면 7/3 − 4/3이 0.999…처럼 나와 내림에서 1%가 사라질 수 있다 → 통분해서 정수로만 계산한다.
   */
  public int fleeChancePct(int allySpdSum, int allyCount, int enemySpdSum, int enemyCount) {
    if (allyCount < 1 || enemyCount < 1) throw new IllegalArgumentException("양쪽 모두 1명 이상");
    long numerator =
        ((long) allySpdSum * enemyCount - (long) enemySpdSum * allyCount) * fleePerSpdPct;
    long raw = fleeBasePct + Math.floorDiv(numerator, (long) allyCount * enemyCount);
    return Math.clamp(raw, fleeMinPct, fleeMaxPct);
  }
}
