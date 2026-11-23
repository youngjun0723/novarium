package com.novarium.battle.dto;

import com.novarium.battle.domain.BattleAction;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import jakarta.validation.constraints.NotNull;

/**
 * 명령 (docs/04 전투 API). turn은 서버가 준 턴 번호 — 다르면 409라서 같은 명령이 두 번 와도 한 번만 반영된다.
 *
 * @param itemCode ITEM일 때 (M7-2 전까지 ITEM은 거부)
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
      // 인벤토리 사용·물약 효과 데이터는 M7-2에서
      case ITEM -> throw new BusinessException(ErrorCode.BATTLE_ITEM_UNAVAILABLE);
      case WAIT -> new BattleAction.Wait();
      case FLEE -> new BattleAction.Flee();
    };
  }
}
