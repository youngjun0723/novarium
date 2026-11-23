package com.novarium.battle.domain;

/** 전투에서 일어난 일. 클라이언트는 이 목록을 순서대로 연출만 한다 (docs/03 §2.1). 유닛은 id로 가리킨다. */
public sealed interface BattleEvent {

  /**
   * 피해 한 번.
   *
   * @param spellCode 때리기면 null
   * @param elementPct 적용된 상성 배율 (연출: 150이면 "효과가 좋다")
   * @param guarded 대기로 줄어든 피해인지
   * @param hpLeft 맞은 뒤 대상 HP
   */
  record Hit(
      int actor,
      int target,
      String spellCode,
      int damage,
      int elementPct,
      boolean guarded,
      int hpLeft)
      implements BattleEvent {}

  record SpellCast(int actor, String spellCode, int mpCost) implements BattleEvent {}

  record ItemUsed(int actor, int target, String itemCode, int hpHealed, int mpRestored)
      implements BattleEvent {}

  record Waited(int actor) implements BattleEvent {}

  record FleeAttempt(int actor, int chancePct, boolean success) implements BattleEvent {}

  record Defeated(int unit) implements BattleEvent {}

  /**
   * @param rewards 승리했을 때만, 아니면 null
   */
  record Ended(BattleState.Status status, BattleState.Rewards rewards) implements BattleEvent {}
}
