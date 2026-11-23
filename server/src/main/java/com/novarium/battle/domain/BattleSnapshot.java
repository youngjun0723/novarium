package com.novarium.battle.domain;

import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import java.util.List;
import java.util.Map;

/**
 * 전투 상태를 그대로 담은 값 (battle.state_json). 도메인 클래스에 JSON 어노테이션을 붙이지 않고, 저장 모양은 이 레코드로만 정한다.
 *
 * <p>{@link BattleState#snapshot()} ↔ {@link BattleState#restore(BattleSnapshot)}. 필드를 바꾸면 이미 저장된
 * 진행 중 전투가 읽히는지 확인한다.
 */
public record BattleSnapshot(
    boolean fleeable,
    BattleState.Status status,
    boolean started,
    int turn,
    Integer actorId,
    BattleState.Rewards rewards,
    List<Unit> units) {

  public record Unit(
      BattleUnit.Kind kind,
      String code,
      Element element,
      StatBlock stats,
      List<Spell> spells,
      int exp,
      int stardust,
      List<BattleUnit.Drop> drops,
      int hp,
      int mp,
      int gauge,
      boolean guarding,
      Map<String, Integer> cooldowns) {}
}
