package com.novarium.battle.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.novarium.battle.domain.Battle;
import com.novarium.battle.domain.BattleEvent;
import com.novarium.battle.domain.BattleState;
import com.novarium.battle.domain.BattleUnit;
import com.novarium.battle.domain.Field;
import com.novarium.battle.domain.Spell;
import com.novarium.student.domain.Element;
import java.util.List;
import java.util.Map;

/**
 * 전투 화면에 필요한 상태 + 이번 요청에서 일어난 일(events, 순서대로 연출). 상태의 기준은 서버이고 클라이언트는 돌려받은 값만 그린다.
 *
 * @param field 이 전투의 들판 (배경·패배 시 돌아갈 마을). 진급 시험이면 null
 * @param fleeable 도망 가능 여부 (진급 시험·보스전은 false)
 * @param actorId 명령을 기다리는 아군 유닛 id. 끝났으면 null
 * @param rewards 승리했을 때만
 * @param levelsGained 승리로 오른 레벨 수 (끝났을 때만)
 * @param petLevelsGained 동행 펫 종 → 오른 레벨 수 (끝났고 동행 펫이 있을 때만)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BattleResponse(
    Long id,
    Field field,
    boolean fleeable,
    BattleState.Status status,
    int turn,
    Integer actorId,
    List<UnitView> units,
    @JsonInclude(JsonInclude.Include.ALWAYS) List<EventView> events,
    BattleState.Rewards rewards,
    Integer levelsGained,
    Map<String, Integer> petLevelsGained) {

  /** 진행 중이거나 이어 받는 응답 (보상 결과 없음) */
  public static BattleResponse of(Battle battle, BattleState state, List<BattleEvent> events) {
    return of(battle, state, events, null, null);
  }

  public static BattleResponse of(
      Battle battle,
      BattleState state,
      List<BattleEvent> events,
      Integer levelsGained,
      Map<String, Integer> petLevelsGained) {
    return new BattleResponse(
        battle.getId(),
        battle.getField(),
        state.fleeable(),
        state.status(),
        state.turn(),
        state.actorId(),
        state.units().stream().map(UnitView::from).toList(),
        events.stream().map(EventView::from).toList(),
        state.rewards(),
        levelsGained,
        petLevelsGained == null || petLevelsGained.isEmpty() ? null : petLevelsGained);
  }

  public record UnitView(
      int id,
      BattleUnit.Side side,
      BattleUnit.Kind kind,
      String code,
      Element element,
      int hp,
      int maxHp,
      int mp,
      int maxMp,
      int gauge,
      boolean guarding,
      boolean alive,
      List<SpellView> spells) {

    static UnitView from(BattleUnit u) {
      return new UnitView(
          u.id(),
          u.side(),
          u.kind(),
          u.code(),
          u.element(),
          u.hp(),
          u.stats().maxHp(),
          u.mp(),
          u.stats().maxMp(),
          u.gauge(),
          u.guarding(),
          u.isAlive(),
          u.spells().stream()
              .map(s ->
                  new SpellView(
                      s.code(), s.element(), s.target(), s.mpCost(), u.cooldown(s.code())))
              .toList());
    }
  }

  public record SpellView(
      String code, Element element, Spell.Target target, int mpCost, int cooldownLeft) {}

  /** 이벤트 한 건. type에 따라 쓰는 필드만 채운다 (나머지는 응답에서 빠짐) */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record EventView(
      String type,
      Integer actor,
      Integer target,
      String spellCode,
      Integer damage,
      Integer elementPct,
      Boolean guarded,
      Integer hpLeft,
      Integer mpCost,
      String itemCode,
      Integer hpHealed,
      Integer mpRestored,
      Integer chancePct,
      Boolean success,
      BattleState.Status status) {

    static EventView from(BattleEvent e) {
      return switch (e) {
        case BattleEvent.Hit h ->
            new EventView(
                "HIT",
                h.actor(),
                h.target(),
                h.spellCode(),
                h.damage(),
                h.elementPct(),
                h.guarded(),
                h.hpLeft(),
                null,
                null,
                null,
                null,
                null,
                null,
                null);
        case BattleEvent.SpellCast c ->
            new EventView(
                "SPELL_CAST",
                c.actor(),
                null,
                c.spellCode(),
                null,
                null,
                null,
                null,
                c.mpCost(),
                null,
                null,
                null,
                null,
                null,
                null);
        case BattleEvent.ItemUsed i ->
            new EventView(
                "ITEM_USED",
                i.actor(),
                i.target(),
                null,
                null,
                null,
                null,
                null,
                null,
                i.itemCode(),
                i.hpHealed(),
                i.mpRestored(),
                null,
                null,
                null);
        case BattleEvent.Waited w ->
            new EventView(
                "WAITED", w.actor(), null, null, null, null, null, null, null, null, null, null,
                null, null, null);
        case BattleEvent.FleeAttempt f ->
            new EventView(
                "FLEE",
                f.actor(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                f.chancePct(),
                f.success(),
                null);
        case BattleEvent.Defeated d ->
            new EventView(
                "DEFEATED",
                null,
                d.unit(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
        case BattleEvent.Ended end ->
            new EventView(
                "ENDED",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                end.status());
      };
    }
  }
}
