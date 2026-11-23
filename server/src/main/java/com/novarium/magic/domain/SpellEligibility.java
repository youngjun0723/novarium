package com.novarium.magic.domain;

import java.util.Set;

/** 배울 조건 (docs/03 §4.1): 학년 → 레벨 → 선행 마법 순으로 확인한다 */
public final class SpellEligibility {

  private SpellEligibility() {}

  public enum Reason {
    OK,
    ALREADY_LEARNED,
    YEAR,
    LEVEL,
    PREREQUISITE
  }

  /** 마법 하나의 배울 조건 (spell 테이블 값) */
  public record Requirement(String code, int year, int level, String requiresSpell) {}

  /**
   * @param learned 이미 익힌 마법 코드
   */
  public static Reason check(Requirement spell, int year, int level, Set<String> learned) {
    if (learned.contains(spell.code())) return Reason.ALREADY_LEARNED;
    if (year < spell.year()) return Reason.YEAR;
    if (level < spell.level()) return Reason.LEVEL;
    if (spell.requiresSpell() != null && !learned.contains(spell.requiresSpell())) {
      return Reason.PREREQUISITE;
    }
    return Reason.OK;
  }
}
