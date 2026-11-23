package com.novarium.battle.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** 몬스터 드랍표 한 줄 (monster_drop). chance%로 itemCode 1개 */
@Embeddable
public record MonsterDrop(
    @Column(name = "item_code", nullable = false) String itemCode,
    @Column(nullable = false) int chance) {

  BattleUnit.Drop toDrop() {
    return new BattleUnit.Drop(itemCode, chance);
  }
}
