package com.novarium.student.domain;

import java.util.Map;

/**
 * 성장 규칙 (docs/03-시스템설계.md §1.2, §5.1). 능력치는 저장하지 않고 레벨·원소·장비로 매번 계산한다.
 *
 * @param base Lv1 능력치
 * @param perLevel 레벨이 하나 오를 때마다 더하는 양
 * @param elementBonus 주 원소별로 레벨당 더하는 양
 * @param expBase 필요 경험치 = floor(expBase × L^expExponent)
 * @param levelCap 전체 레벨 상한
 * @param firstYearCap 1학년 레벨 상한 (진급 시험 전)
 */
public record GrowthRule(
    StatBlock base,
    StatBlock perLevel,
    Map<Element, StatBlock> elementBonus,
    int expBase,
    double expExponent,
    int levelCap,
    int firstYearCap) {

  public GrowthRule {
    elementBonus = Map.copyOf(elementBonus);
    if (firstYearCap < 1 || firstYearCap > levelCap || expBase < 1 || expExponent <= 0) {
      throw new IllegalArgumentException("성장 규칙이 올바르지 않습니다");
    }
  }

  /** docs/03 §1.2 기본값 (테스트·기본 설정용) */
  public static GrowthRule defaults() {
    return new GrowthRule(
        new StatBlock(60, 20, 8, 10, 6, 10),
        new StatBlock(8, 3, 2, 2, 1, 1),
        Map.of(
            Element.FIRE, new StatBlock(0, 1, 0, 1, 0, 0),
            Element.FROST, new StatBlock(2, 0, 0, 0, 1, 0)),
        20,
        1.5,
        15,
        10);
  }

  /** level에서 다음 레벨까지 필요한 경험치 */
  public int expToNext(int level) {
    return (int) Math.floor(expBase * Math.pow(level, expExponent));
  }

  public int levelCapFor(int year) {
    return year <= 1 ? firstYearCap : levelCap;
  }

  /**
   * @param equipmentMag 장비(지팡이)가 더하는 마력
   */
  public StatBlock stats(int level, Element element, int equipmentMag) {
    int growth = level - 1;
    StatBlock bonus = elementBonus.getOrDefault(element, StatBlock.ZERO);
    return base.plus(perLevel.times(growth))
        .plus(bonus.times(growth))
        .plus(new StatBlock(0, 0, 0, equipmentMag, 0, 0));
  }
}
