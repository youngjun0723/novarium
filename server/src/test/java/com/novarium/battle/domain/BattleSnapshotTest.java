package com.novarium.battle.domain;

import static com.novarium.student.domain.Element.FIRE;
import static com.novarium.student.domain.Element.FROST;
import static org.assertj.core.api.Assertions.assertThat;

import com.novarium.battle.domain.BattleAction.Attack;
import com.novarium.battle.domain.BattleAction.CastSpell;
import com.novarium.battle.domain.BattleState.Status;
import com.novarium.battle.domain.BattleUnit.Drop;
import com.novarium.common.random.SeededRandom;
import com.novarium.student.domain.StatBlock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * 전투 상태 저장·복원 (docs/03 §2.6: 상태는 battle.state_json에). 명령마다 JSON으로 저장했다가 다시 읽어 이어 가도 끊김 없이 한 결과와 같아야
 * 새로고침·서버 재시작 후에도 같은 전투가 이어진다.
 */
class BattleSnapshotTest {

  static final BattleEngine ENGINE = new BattleEngine(BattleRule.defaults());
  static final JsonMapper JSON = JsonMapper.builder().build();
  static final Spell FROST_1 = new Spell("FROST_1", FROST, Spell.Target.SINGLE, 11, 3, 0);
  static final Spell CLAW = new Spell("CLAW", FIRE, Spell.Target.SINGLE, 15, 0, 2);
  static final Spell EMBER = new Spell("EMBER", FIRE, Spell.Target.SINGLE, 10, 0, 0);

  static BattleState party() {
    BattleUnit student =
        BattleUnit.student(
            "루미", FROST, new StatBlock(120, 30, 10, 10, 6, 12), 120, 30, List.of(FROST_1));
    BattleUnit pet =
        BattleUnit.pet("EMBER_FOX", FIRE, new StatBlock(80, 0, 8, 8, 5, 11), 80, List.of(CLAW));
    BattleUnit caster =
        BattleUnit.monster(
            "EMBER_NEWT",
            FIRE,
            new StatBlock(60, 0, 9, 6, 3, 9),
            List.of(EMBER),
            6,
            4,
            List.of(new Drop("HP_POTION", 30)));
    BattleUnit bat =
        BattleUnit.monster(
            "ASH_BAT", FIRE, new StatBlock(50, 0, 9, 6, 3, 16), List.of(), 9, 5, List.of());
    return BattleState.of(List.of(student, pet), List.of(caster, bat), true);
  }

  static BattleAction choose(BattleState s) {
    BattleUnit me = s.unit(s.actorId());
    int target = s.alive(BattleUnit.Side.ENEMY).getFirst().id();
    if (me.kind() == BattleUnit.Kind.STUDENT && me.mp() >= 3) {
      return new CastSpell("FROST_1", target);
    }
    if (me.kind() == BattleUnit.Kind.PET && me.cooldown("CLAW") == 0) {
      return new CastSpell("CLAW", target);
    }
    return new Attack(target);
  }

  static BattleState roundTrip(BattleState s) {
    return BattleState.restore(
        JSON.readValue(JSON.writeValueAsString(s.snapshot()), BattleSnapshot.class));
  }

  /** persist면 명령마다 상태를 JSON 문자열로, 난수를 long으로 저장했다가 새 객체로 복원한다 (DB 왕복 흉내) */
  static List<BattleEvent> playOut(boolean persist) {
    BattleState s = party();
    SeededRandom rnd = new SeededRandom(2026);
    List<BattleEvent> all = new ArrayList<>(ENGINE.start(s, rnd));
    for (int i = 0; s.status() == Status.ONGOING; i++) {
      assertThat(i).isLessThan(200);
      if (persist) {
        s = roundTrip(s);
        rnd = new SeededRandom(rnd.state());
      }
      all.addAll(ENGINE.command(s, s.actorId(), choose(s), rnd));
    }
    return all;
  }

  @Test
  void 명령마다_JSON으로_저장했다_복원해도_결과가_같다() {
    List<BattleEvent> continuous = playOut(false);

    assertThat(playOut(true)).isEqualTo(continuous);
    assertThat(continuous.getLast()).isInstanceOf(BattleEvent.Ended.class);
  }

  @Test
  void 스냅샷은_HP_게이지_대기_쿨타임_턴_차례까지_담는다() {
    BattleState s = party();
    ENGINE.start(s, new ScriptedRandom(0, 0, 0, 0));
    ENGINE.command(s, s.actorId(), new BattleAction.Wait(), new ScriptedRandom());
    if (s.unit(s.actorId()).kind() == BattleUnit.Kind.PET) {
      ENGINE.command(s, s.actorId(), new CastSpell("CLAW", 2), new ScriptedRandom());
    }

    BattleState restored = roundTrip(s);

    assertThat(restored.snapshot()).isEqualTo(s.snapshot());
    assertThat(restored.turn()).isEqualTo(s.turn());
    assertThat(restored.actorId()).isEqualTo(s.actorId());
    for (BattleUnit u : s.units()) {
      BattleUnit r = restored.unit(u.id());
      assertThat(r.hp()).isEqualTo(u.hp());
      assertThat(r.gauge()).isEqualTo(u.gauge());
      assertThat(r.guarding()).isEqualTo(u.guarding());
      assertThat(r.cooldown("CLAW")).isEqualTo(u.cooldown("CLAW"));
    }
  }

  @Test
  void 쓰러진_유닛과_끝난_전투의_보상도_복원된다() {
    BattleUnit student =
        BattleUnit.student("루미", FROST, new StatBlock(60, 20, 10, 10, 6, 20), 60, 20, List.of());
    BattleUnit weak =
        BattleUnit.monster(
            "SNOW_HARE",
            FROST,
            new StatBlock(1, 0, 6, 5, 3, 1),
            List.of(),
            6,
            4,
            List.of(new Drop("HP_POTION", 100)));
    BattleState s = BattleState.of(List.of(student), List.of(weak), true);
    ENGINE.start(s, new ScriptedRandom(0, 0));
    ENGINE.command(s, 0, new Attack(1), new ScriptedRandom());

    BattleState restored = roundTrip(s);

    assertThat(restored.status()).isEqualTo(Status.WON);
    assertThat(restored.rewards()).isEqualTo(new BattleState.Rewards(6, 4, List.of("HP_POTION")));
    assertThat(restored.unit(1).isAlive()).isFalse();
    assertThat(restored.actorId()).isNull();
  }
}
