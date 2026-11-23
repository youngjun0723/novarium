package com.novarium.battle.domain;

import com.novarium.student.domain.Element;
import java.util.Objects;

/**
 * 전투에서 쓰는 마법·펫 스킬·몬스터 마법 (docs/03 §4.1, §6.4). 마법 피해 공식의 위력으로 쓴다.
 *
 * @param cooldown 쓴 뒤 자기 차례가 이만큼 지나야 다시 쓸 수 있다 (펫 스킬. 마법은 0)
 */
public record Spell(
    String code, Element element, Target target, int power, int mpCost, int cooldown) {

  public enum Target {
    SINGLE,
    ALL
  }

  public Spell {
    Objects.requireNonNull(code);
    Objects.requireNonNull(target);
    if (power < 0 || mpCost < 0 || cooldown < 0) {
      throw new IllegalArgumentException("마법 수치가 올바르지 않습니다");
    }
  }
}
