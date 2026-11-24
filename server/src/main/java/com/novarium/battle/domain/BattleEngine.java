package com.novarium.battle.domain;

import com.novarium.battle.domain.BattleAction.Attack;
import com.novarium.battle.domain.BattleAction.CastSpell;
import com.novarium.battle.domain.BattleAction.Flee;
import com.novarium.battle.domain.BattleAction.UseItem;
import com.novarium.battle.domain.BattleAction.Wait;
import com.novarium.battle.domain.BattleEvent.Defeated;
import com.novarium.battle.domain.BattleEvent.Ended;
import com.novarium.battle.domain.BattleEvent.FleeAttempt;
import com.novarium.battle.domain.BattleEvent.Hit;
import com.novarium.battle.domain.BattleEvent.ItemUsed;
import com.novarium.battle.domain.BattleEvent.SpellCast;
import com.novarium.battle.domain.BattleEvent.Waited;
import com.novarium.battle.domain.BattleState.Rewards;
import com.novarium.battle.domain.BattleState.Status;
import com.novarium.battle.domain.BattleUnit.Drop;
import com.novarium.battle.domain.BattleUnit.Kind;
import com.novarium.battle.domain.BattleUnit.Side;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.common.random.RandomProvider;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * CTB 전투 규칙 (docs/03-시스템설계.md §2). 상태({@link BattleState})를 받아 바꾸고 일어난 일을 이벤트로 돌려준다.
 *
 * <p>Spring·DB·시계·전역 난수를 쓰지 않는 순수 도메인이라 같은 상태 + 같은 난수열 + 같은 명령 → 항상 같은 결과다. 아군 차례가 되면 멈추고(시간 정지)
 * 명령을 기다리며, 적 차례는 그 자리에서 처리한다.
 */
public final class BattleEngine {

  private static final Comparator<BattleUnit> TURN_ORDER =
      Comparator.comparingInt(BattleUnit::gauge)
          .thenComparingInt(u -> u.stats().spd())
          // id가 작을수록 먼저: 아군 → 적, 편성 순서
          .thenComparing(BattleUnit::id, Comparator.reverseOrder());

  private final BattleRule rule;

  public BattleEngine(BattleRule rule) {
    this.rule = Objects.requireNonNull(rule);
  }

  /** 시작 게이지를 뽑고 첫 아군 차례(또는 전투 끝)까지 진행한다 */
  public List<BattleEvent> start(BattleState s, RandomProvider rnd) {
    if (s.started()) throw new IllegalStateException("이미 시작한 전투입니다");
    s.markStarted();
    for (BattleUnit u : s.units()) u.setGauge(rnd.between(0, rule.startGaugeMax()));
    List<BattleEvent> events = new ArrayList<>();
    advance(s, rnd, events);
    return events;
  }

  /**
   * 지금 차례인 아군의 명령을 처리하고 다음 아군 차례(또는 전투 끝)까지 진행한다.
   *
   * <p>검사를 모두 통과한 뒤에야 상태를 바꾼다 → 거절된 명령은 상태·난수를 전혀 건드리지 않는다.
   */
  public List<BattleEvent> command(
      BattleState s, int actorId, BattleAction action, RandomProvider rnd) {
    if (s.status() != Status.ONGOING) throw new BusinessException(ErrorCode.BATTLE_NOT_ONGOING);
    if (s.actorId() == null || s.actorId() != actorId) {
      throw new BusinessException(ErrorCode.BATTLE_NOT_YOUR_TURN);
    }
    BattleUnit actor = s.unit(actorId);
    List<BattleEvent> events = new ArrayList<>();

    switch (action) {
      case Attack a -> {
        BattleUnit target = aliveUnit(s, a.target(), Side.ENEMY);
        endTurn(actor, 0);
        hit(actor, target, null, rnd, events);
      }
      case CastSpell c -> {
        Spell spell =
            actor
                .spell(c.spellCode())
                .orElseThrow(() -> new BusinessException(ErrorCode.BATTLE_UNKNOWN_SPELL));
        if (actor.cooldown(spell.code()) > 0) {
          throw new BusinessException(ErrorCode.BATTLE_SPELL_COOLDOWN);
        }
        if (actor.mp() < spell.mpCost())
          throw new BusinessException(ErrorCode.BATTLE_NOT_ENOUGH_MP);
        List<BattleUnit> targets =
            spell.target() == Spell.Target.ALL
                ? s.alive(Side.ENEMY)
                : List.of(aliveUnit(s, c.target(), Side.ENEMY));
        endTurn(actor, 0);
        cast(actor, spell, targets, rnd, events);
      }
      case UseItem i -> {
        BattleUnit target = aliveUnit(s, i.target(), Side.ALLY);
        // 회복할 게 없으면 물약·턴을 쓰지 않는다 (전투 밖 사용과 같은 규칙, 검사 후 변경)
        boolean hpHelps = i.hp() > 0 && target.hp() < target.stats().maxHp();
        boolean mpHelps = i.mp() > 0 && target.mp() < target.stats().maxMp();
        if (!hpHelps && !mpHelps) throw new BusinessException(ErrorCode.ITEM_NO_EFFECT);
        endTurn(actor, 0);
        events.add(
            new ItemUsed(
                actor.id(),
                target.id(),
                i.itemCode(),
                target.heal(i.hp()),
                target.restoreMp(i.mp())));
      }
      case Wait w -> {
        endTurn(actor, rule.waitGauge());
        actor.setGuarding(true);
        events.add(new Waited(actor.id()));
      }
      case Flee f -> {
        if (actor.kind() != Kind.STUDENT || !s.fleeable()) {
          throw new BusinessException(ErrorCode.BATTLE_CANNOT_FLEE);
        }
        int chance = fleeChance(s.alive(Side.ALLY), s.alive(Side.ENEMY));
        boolean success = rnd.nextInt(100) < chance;
        endTurn(actor, 0);
        events.add(new FleeAttempt(actor.id(), chance, success));
        if (success) finish(s, Status.FLED, null, events);
      }
    }

    s.setActorId(null);
    s.nextTurn();
    checkEnd(s, rnd, events);
    advance(s, rnd, events);
    return events;
  }

  /** 다음 아군 차례가 오거나 전투가 끝날 때까지 시간을 흘리고 적 차례를 처리한다 */
  private void advance(BattleState s, RandomProvider rnd, List<BattleEvent> events) {
    while (s.status() == Status.ONGOING) {
      BattleUnit next = nextActor(s);
      next.setGuarding(false); // 대기 효과는 다음 자기 차례까지
      next.tickCooldowns();
      if (next.side() == Side.ALLY) {
        s.setActorId(next.id());
        return;
      }
      monsterTurn(s, next, rnd, events);
      checkEnd(s, rnd, events);
    }
  }

  /**
   * 살아 있는 유닛의 게이지를 가장 먼저 가득 차는 유닛에 맞춰 한꺼번에 올리고(§2.2), 가득 찬 유닛 중 게이지 → spd → id 순으로 고른다. 틱을 하나씩 세지
   * 않고 필요한 틱 수를 바로 계산한다.
   */
  BattleUnit nextActor(BattleState s) {
    List<BattleUnit> alive = s.units().stream().filter(BattleUnit::isAlive).toList();
    int full = rule.gaugeFull();
    if (alive.stream().noneMatch(u -> u.gauge() >= full)) {
      int ticks =
          alive.stream()
              .mapToInt(u -> Math.ceilDiv(full - u.gauge(), u.stats().spd()))
              .min()
              .orElseThrow();
      alive.forEach(u -> u.addGauge(u.stats().spd() * ticks));
    }
    return alive.stream().filter(u -> u.gauge() >= full).max(TURN_ORDER).orElseThrow();
  }

  /** 몬스터 AI (§3.2): 쓸 수 있는 마법이 있으면 일정 확률로 마법, 아니면 때리기. 대상은 살아 있는 아군 중 무작위 */
  private void monsterTurn(
      BattleState s, BattleUnit monster, RandomProvider rnd, List<BattleEvent> events) {
    List<BattleUnit> targets = s.alive(Side.ALLY);
    List<Spell> usable =
        monster.spells().stream()
            .filter(sp -> monster.cooldown(sp.code()) == 0 && monster.mp() >= sp.mpCost())
            .toList();
    endTurn(monster, 0);
    if (!usable.isEmpty() && rnd.nextInt(100) < rule.monsterSpellChancePct()) {
      Spell spell = usable.get(rnd.nextInt(usable.size()));
      List<BattleUnit> hitTargets =
          spell.target() == Spell.Target.ALL ? targets : List.of(pick(targets, rnd));
      cast(monster, spell, hitTargets, rnd, events);
    } else {
      hit(monster, pick(targets, rnd), null, rnd, events);
    }
  }

  private static BattleUnit pick(List<BattleUnit> units, RandomProvider rnd) {
    return units.get(rnd.nextInt(units.size()));
  }

  private void cast(
      BattleUnit caster,
      Spell spell,
      List<BattleUnit> targets,
      RandomProvider rnd,
      List<BattleEvent> events) {
    caster.spend(spell);
    events.add(new SpellCast(caster.id(), spell.code(), spell.mpCost()));
    for (BattleUnit target : targets) hit(caster, target, spell, rnd, events);
  }

  /**
   * 피해 (§2.4). 물리 max(1, atk×2 − def), 마법 max(1, 위력 + mag×2 − def/2) → × 상성 × 난수 후 내림 → 대기 중이면 감소 →
   * 최소 1. 퍼센트끼리 정수로 곱해 부동소수 오차가 없다.
   */
  private void hit(
      BattleUnit attacker,
      BattleUnit target,
      Spell spell,
      RandomProvider rnd,
      List<BattleEvent> events) {
    int base =
        spell == null
            ? Math.max(1, attacker.stats().atk() * 2 - target.stats().def())
            : Math.max(
                1, power(attacker, spell) + attacker.stats().mag() * 2 - target.stats().def() / 2);
    int elementPct = rule.elementPct(spell == null ? null : spell.element(), target.element());
    int randomPct = rnd.between(rule.randomMinPct(), rule.randomMaxPct());
    long damage = (long) base * elementPct * randomPct / 10_000;
    boolean guarded = target.guarding();
    if (guarded) damage = damage * rule.waitDamagePct() / 100;
    int dealt = (int) Math.max(1, Math.min(damage, Integer.MAX_VALUE));

    target.takeDamage(dealt);
    events.add(
        new Hit(
            attacker.id(),
            target.id(),
            spell == null ? null : spell.code(),
            dealt,
            elementPct,
            guarded,
            target.hp()));
    if (!target.isAlive()) events.add(new Defeated(target.id()));
  }

  /** 학생이 주 원소 마법을 쓰면 위력 증가 (§4.1) */
  private int power(BattleUnit caster, Spell spell) {
    if (caster.kind() == Kind.STUDENT && spell.element() == caster.element()) {
      return spell.power() * rule.mainElementPowerPct() / 100;
    }
    return spell.power();
  }

  private static void endTurn(BattleUnit actor, int gauge) {
    actor.setGauge(gauge);
  }

  /** 학생이 쓰러지면 패배(펫이 살아 있어도), 적이 모두 쓰러지면 승리 */
  private void checkEnd(BattleState s, RandomProvider rnd, List<BattleEvent> events) {
    if (s.status() != Status.ONGOING) return;
    if (!s.student().isAlive()) {
      finish(s, Status.LOST, null, events);
    } else if (s.alive(Side.ENEMY).isEmpty()) {
      finish(s, Status.WON, rewards(s, rnd), events);
    }
  }

  /** 몬스터별 경험치·별가루 합 + 드랍표를 몬스터 편성 순서대로 판정 (§2.5) */
  private static Rewards rewards(BattleState s, RandomProvider rnd) {
    int exp = 0;
    int stardust = 0;
    List<String> items = new ArrayList<>();
    for (BattleUnit u : s.units()) {
      if (u.side() != Side.ENEMY) continue;
      exp += u.exp();
      stardust += u.stardust();
      for (Drop drop : u.drops()) {
        if (rnd.nextInt(100) < drop.chancePct()) items.add(drop.itemCode());
      }
    }
    return new Rewards(exp, stardust, items);
  }

  private static void finish(
      BattleState s, Status status, Rewards rewards, List<BattleEvent> events) {
    s.finish(status, rewards);
    events.add(new Ended(status, rewards));
  }

  /** 살아 있는 그쪽 편 유닛이 아니면 BATTLE_INVALID_TARGET */
  private static BattleUnit aliveUnit(BattleState s, Integer id, Side side) {
    BattleUnit u = id == null ? null : s.unitOrNull(id);
    if (u == null || u.side() != side || !u.isAlive()) {
      throw new BusinessException(ErrorCode.BATTLE_INVALID_TARGET);
    }
    return u;
  }

  /** 살아 있는 유닛의 spd 합·수로 (§2.3) */
  private int fleeChance(List<BattleUnit> allies, List<BattleUnit> enemies) {
    return rule.fleeChancePct(spdSum(allies), allies.size(), spdSum(enemies), enemies.size());
  }

  private static int spdSum(List<BattleUnit> units) {
    return units.stream().mapToInt(u -> u.stats().spd()).sum();
  }
}
