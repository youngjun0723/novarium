package com.novarium.battle.dto;

import com.novarium.battle.domain.BattleAction;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import jakarta.validation.constraints.NotNull;

/**
 * 명령 (docs/04 전투 API). turn은 서버가 준 턴 번호 — 다르면 409라서 같은 명령이 두 번 와도 한 번만 반영된다.
 *
 * @param itemCode ITEM일 때 (소모품, 가방에서 1개 쓴다)
 * @param target 대상 유닛 id. 전체 마법·대기·도망은 없어도 된다
 */
public record BattleCommandRequest(
    @NotNull Integer turn,
    @NotNull Integer actor,
    @NotNull ActionType action,
    String spellCode,
    String itemCode,
    Integer target) {

  public enum ActionType {
    ATTACK,
    SPELL,
    ITEM,
    WAIT,
    FLEE
  }

  public BattleAction toAction() {
    return switch (action) {
      case ATTACK -> {
        if (target == null) throw new BusinessException(ErrorCode.BATTLE_INVALID_TARGET);
        yield new BattleAction.Attack(target);
      }
      case SPELL -> {
        if (spellCode == null) throw new BusinessException(ErrorCode.BATTLE_UNKNOWN_SPELL);
        yield new BattleAction.CastSpell(spellCode, target);
      }
      // 회복량은 서버의 아이템 데이터로 채워야 해서 BattleService가 만든다 (M7-2)
      case ITEM -> throw new BusinessException(ErrorCode.ITEM_NOT_USABLE);
      case WAIT -> new BattleAction.Wait();
      case FLEE -> new BattleAction.Flee();
    };
  }
}
