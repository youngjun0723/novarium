package com.novarium.battle.domain;

/** 아군 명령 5종 (docs/03 §2.3). sealed라서 엔진의 switch가 빠진 행동 없이 모두 처리하는지 컴파일러가 확인한다. */
public sealed interface BattleAction {

  /** 때리기: 적 1 */
  record Attack(int target) implements BattleAction {}

  /** 마법·펫 스킬. 전체 대상 마법이면 target은 무시(null 가능) */
  record CastSpell(String spellCode, Integer target) implements BattleAction {}

  /** 소모품: 아군 1. 보유 확인·차감과 효과 수치(hp, mp)는 서비스가 아이템 데이터로 채운다 */
  record UseItem(String itemCode, int hp, int mp, int target) implements BattleAction {
    public UseItem {
      if (hp < 0 || mp < 0) throw new IllegalArgumentException("회복량은 음수일 수 없습니다");
    }
  }

  /** 대기: 다음 자기 차례까지 받는 피해 감소, 게이지를 중간부터 */
  record Wait() implements BattleAction {}

  /** 도망: 학생만 */
  record Flee() implements BattleAction {}
}
