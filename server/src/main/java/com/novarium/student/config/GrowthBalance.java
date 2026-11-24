package com.novarium.student.config;

import com.novarium.student.domain.Element;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.StatBlock;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 성장 수치 (game-balance.yml의 balance.growth.*). 잘못된 값은 GrowthRule 생성 때(서버 시작 시) 실패한다.
 *
 * @param initialCredits 가입 때 주는 학점
 */
@ConfigurationProperties("balance.growth")
public record GrowthBalance(
    StatBlock base,
    StatBlock perLevel,
    Map<Element, StatBlock> elementBonus,
    int expBase,
    double expExponent,
    int levelCap,
    int firstYearCap,
    int initialCredits) {

  public GrowthBalance {
    if (base == null || perLevel == null) {
      throw new IllegalStateException("game-balance.yml balance.growth: base·per-level이 필요합니다");
    }
    elementBonus = elementBonus == null ? Map.of() : Map.copyOf(elementBonus);
    if (levelCap > DB_MAX_LEVEL || initialCredits < 0 || initialCredits > DB_MAX_CREDITS) {
      throw new IllegalStateException(
          "game-balance.yml balance.growth: level-cap ≤ "
              + DB_MAX_LEVEL
              + ", initial-credits 0~"
              + DB_MAX_CREDITS);
    }
    // GrowthRule의 검증을 여기서 한 번 돌려, 잘못된 값이면 첫 요청이 아니라 서버 시작 때 실패시킨다
    new GrowthRule(base, perLevel, elementBonus, expBase, expExponent, levelCap, firstYearCap);
  }

  /** V3 마이그레이션의 ck_student_level, ck_student_credits와 같은 값 */
  static final int DB_MAX_LEVEL = 15;

  static final int DB_MAX_CREDITS = com.novarium.student.domain.Student.MAX_CREDITS;

  public GrowthRule rule() {
    return new GrowthRule(
        base, perLevel, elementBonus, expBase, expExponent, levelCap, firstYearCap);
  }
}
