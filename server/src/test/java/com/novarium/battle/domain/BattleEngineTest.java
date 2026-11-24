package com.novarium.battle.domain;

import static com.novarium.student.domain.Element.FIRE;
import static com.novarium.student.domain.Element.FROST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.common.random.RandomProvider;
import com.novarium.common.random.SeededRandom;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 전투 엔진 (docs/03-시스템설계.md §2). 난수는 ScriptedRandom(넣은 값 → 다 쓰면 가운데 값)이나 고정 시드로 고정한다.
 *
 * <p>start가 처음 뽑는 난수는 유닛별 시작 게이지(편성 순서)라서 각 테스트는 그 값부터 넣는다.
 */
class BattleEngineTest {

  static final BattleEngine ENGINE = new BattleEngine(BattleRule.defaults());

  static final Spell FIRE_1 = new Spell("FIRE_1", FIRE, Spell.Target.SINGLE, 12, 3, 0);
  static final Spell FROST_1 = new Spell("FROST_1", FROST, Spell.Target.SINGLE, 11, 3, 0);
  static final Spell FIRE_3 = new Spell("FIRE_3", FIRE, Spell.Target.ALL, 22, 12, 0);
  static final Spell CLAW = new Spell("CLAW", FIRE, Spell.Target.SINGLE, 15, 0, 2);
  static final Spell EMBER = new Spell("EMBER", FIRE, Spell.Target.SINGLE, 10, 0, 0);

  /** HP 200, atk 10, mag 10, def 6 */
  static BattleUnit student(Element element, int spd) {
    return BattleUnit.student(
        "루미",
        element,
        new StatBlock(200, 30, 10, 10, 6, spd),
        200,
        30,
        List.of(FIRE_1, FROST_1, FIRE_3));
  }

  static BattleUnit student(int spd) {
    return student(FROST, spd);
  }

  static BattleUnit pet(int spd) {
    return BattleUnit.pet(
        "EMBER_FOX", FIRE, new StatBlock(200, 0, 8, 8, 5, spd), 200, List.of(CLAW));
  }

  /** HP 999, atk 10, def 3, 보상 없음 */
  static BattleUnit monster(Element element, int spd) {
    return BattleUnit.monster(
        "EMBER_NEWT", element, new StatBlock(999, 0, 10, 4, 3, spd), List.of(), 0, 0, List.of());
  }

  static BattleUnit monster(int spd) {
    return monster(FIRE, spd);
  }

  static BattleState battle(List<BattleUnit> allies, List<BattleUnit> enemies) {
    return BattleState.of(allies, enemies, true);
  }

  static void assertRejected(Runnable action, ErrorCode expected) {
    assertThatThrownBy(action::run)
        .isInstanceOf(BusinessException.class)
        .extracting("errorCode")
        .isEqualTo(expected);
  }

  static List<Hit> hits(List<BattleEvent> events) {
    return events.stream().filter(Hit.class::isInstance).map(Hit.class::cast).toList();
  }

  @Nested
  class 행동_순서 {

    @Test
    void 빠른_쪽이_먼저_자주_움직이고_게이지가_같으면_spd가_큰_쪽() {
      // 학생 spd 10, 몬스터 spd 20, 둘 다 게이지 0에서 시작
      // 5틱: 몬스터 100 → 행동 / 다시 5틱: 둘 다 100 → spd 큰 몬스터 / 학생 차례
      BattleState s = battle(List.of(student(10)), List.of(monster(20)));

      List<BattleEvent> events = ENGINE.start(s, new ScriptedRandom(0, 0));

      assertThat(hits(events)).extracting(Hit::actor).containsExactly(1, 1);
      assertThat(s.actorId()).isEqualTo(0);
      assertThat(s.status()).isEqualTo(Status.ONGOING);
    }

    @Test
    void 게이지가_더_많이_넘친_쪽이_spd보다_먼저() {
      // 학생 25에서 spd 10, 몬스터 0에서 spd 13 → 둘 다 8틱 후 학생 105, 몬스터 104
      BattleState s = battle(List.of(student(10)), List.of(monster(13)));

      List<BattleEvent> events = ENGINE.start(s, new ScriptedRandom(25, 0));

      assertThat(events).isEmpty();
      assertThat(s.actorId()).isEqualTo(0);
    }

    @Test
    void 게이지와_spd가_같으면_아군_먼저_그다음_편성_순서() {
      BattleState s = battle(List.of(student(10), pet(10)), List.of(monster(10)));

      assertThat(ENGINE.start(s, new ScriptedRandom(0, 0, 0))).isEmpty();
      assertThat(s.actorId()).as("학생").isEqualTo(0);

      ENGINE.command(s, 0, new Attack(2), new ScriptedRandom());
      assertThat(s.actorId()).as("펫").isEqualTo(1);

      List<BattleEvent> events = ENGINE.command(s, 1, new Attack(2), new ScriptedRandom());
      assertThat(hits(events)).extracting(Hit::actor).as("펫 → 몬스터").containsExactly(1, 2);
      assertThat(s.actorId()).as("한 바퀴 돌아 다시 학생").isEqualTo(0);
    }

    @Test
    void 시작_게이지는_0에서_30_사이_난수() {
      BattleState s = battle(List.of(student(10)), List.of(monster(10)));

      ENGINE.start(s, new ScriptedRandom(30, 0));

      // 학생은 30에서 7틱(100), 몬스터는 0에서 70 → 학생 먼저
      assertThat(s.actorId()).isEqualTo(0);
      assertThat(s.unit(1).gauge()).isEqualTo(70);
    }

    @Test
    void 명령을_받아들일_때마다_turn이_오른다() {
      BattleState s = battle(List.of(student(20)), List.of(monster(1)));
      ENGINE.start(s, new ScriptedRandom(0, 0));
      assertThat(s.turn()).isZero();

      ENGINE.command(s, 0, new Attack(1), new ScriptedRandom());
      ENGINE.command(s, 0, new Wait(), new ScriptedRandom());

      assertThat(s.turn()).isEqualTo(2);
    }
  }

  @Nested
  class 대기 {

    @Test
    void 게이지_50에서_다시_시작해_빨리_돌아온다() {
      // 학생 spd 10, 몬스터 spd 11: 시작하면 몬스터가 한 번 때리고 학생 차례 (학생 100, 몬스터 0)
      BattleState waiting = battle(List.of(student(10)), List.of(monster(11)));
      ENGINE.start(waiting, new ScriptedRandom(0, 0));
      BattleState attacking = battle(List.of(student(10)), List.of(monster(11)));
      ENGINE.start(attacking, new ScriptedRandom(0, 0));

      // 대기: 학생 50 → 5틱 만에 다시 학생 (몬스터 55)
      assertThat(ENGINE.command(waiting, 0, new Wait(), new ScriptedRandom()))
          .containsExactly(new Waited(0));
      assertThat(waiting.actorId()).isEqualTo(0);

      // 때리기: 학생 0 → 10틱 동안 몬스터(110)가 먼저 한 번 더 때린다
      List<BattleEvent> events = ENGINE.command(attacking, 0, new Attack(1), new ScriptedRandom());
      assertThat(hits(events)).extracting(Hit::actor).containsExactly(0, 1);
    }

    @Test
    void 다음_자기_차례까지_받는_피해가_절반이고_차례가_오면_풀린다() {
      // 학생 spd 10, 몬스터 spd 25 → 몬스터가 두 번 때린 뒤 학생 차례(학생 100, 몬스터 50)
      BattleState s = battle(List.of(student(10)), List.of(monster(25)));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      // 대기 → 학생 50, 몬스터 50 → 몬스터가 먼저 때림: (10×2 − 6) = 14 → 절반 7
      List<BattleEvent> afterWait = ENGINE.command(s, 0, new Wait(), new ScriptedRandom());

      assertThat(afterWait).hasSize(2);
      Hit guarded = (Hit) afterWait.get(1);
      assertThat(guarded.guarded()).isTrue();
      assertThat(guarded.damage()).isEqualTo(7);
      assertThat(s.actorId()).isEqualTo(0);
      assertThat(s.unit(0).guarding()).as("자기 차례가 오면 풀림").isFalse();

      // 그다음 몬스터 공격은 원래 피해
      List<BattleEvent> afterAttack = ENGINE.command(s, 0, new Attack(1), new ScriptedRandom());
      Hit normal = hits(afterAttack).stream().filter(h -> h.actor() == 1).findFirst().orElseThrow();
      assertThat(normal.guarded()).isFalse();
      assertThat(normal.damage()).isEqualTo(14);
    }
  }

  @Nested
  class 피해_공식 {

    BattleState studentFirst(BattleUnit target) {
      return battle(List.of(student(FROST, 20)), List.of(target));
    }

    @ParameterizedTest(name = "난수 {0} → 피해 {1}")
    @CsvSource({"0, 15", "10, 17", "20, 18"})
    void 때리기는_atk_곱하기_2_빼기_def에_난수_90에서_110퍼센트_후_내림(int roll, int damage) {
      // 10×2 − 3 = 17 → 90%: 15.3 / 100%: 17 / 110%: 18.7
      BattleState s = studentFirst(monster(1));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      List<BattleEvent> events = ENGINE.command(s, 0, new Attack(1), new ScriptedRandom(roll));

      assertThat(events).containsExactly(new Hit(0, 1, null, damage, 100, false, 999 - damage));
    }

    @Test
    void 때리기는_무속성이라_상성_배율이_없다() {
      BattleState s = studentFirst(monster(FROST, 1));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      Hit hit = hits(ENGINE.command(s, 0, new Attack(1), new ScriptedRandom())).getFirst();

      assertThat(hit.elementPct()).isEqualTo(100);
      assertThat(hit.damage()).isEqualTo(17);
    }

    @Test
    void 피해는_최소_1() {
      BattleUnit tough =
          BattleUnit.monster(
              "WALL", FIRE, new StatBlock(999, 0, 1, 1, 500, 1), List.of(), 0, 0, List.of());
      BattleState s = studentFirst(tough);
      ENGINE.start(s, new ScriptedRandom(0, 0));

      assertThat(
              hits(ENGINE.command(s, 0, new Attack(1), new ScriptedRandom(0))).getFirst().damage())
          .isEqualTo(1);
    }

    @Test
    void 마법은_위력_더하기_mag_곱하기_2_빼기_def_절반에_상성_약점이면_150퍼센트() {
      // 서리 학생이 불 마법(주 원소 아님): 12 + 10×2 − 3/2 = 31 → 서리 몬스터에 불 = 150% → 46
      BattleState s = studentFirst(monster(FROST, 1));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      List<BattleEvent> events =
          ENGINE.command(s, 0, new CastSpell("FIRE_1", 1), new ScriptedRandom());

      assertThat(events)
          .containsExactly(
              new SpellCast(0, "FIRE_1", 3), new Hit(0, 1, "FIRE_1", 46, 150, false, 953));
      assertThat(s.unit(0).mp()).isEqualTo(27);
    }

    @Test
    void 같은_원소에는_50퍼센트() {
      BattleState s = studentFirst(monster(FIRE, 1));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      Hit hit =
          hits(ENGINE.command(s, 0, new CastSpell("FIRE_1", 1), new ScriptedRandom())).getFirst();

      assertThat(hit.elementPct()).isEqualTo(50);
      assertThat(hit.damage()).isEqualTo(15); // 31 × 0.5 = 15.5
    }

    @Test
    void 주_원소_마법은_위력_20퍼센트_증가() {
      // 불 학생: 위력 12 × 1.2 = 14 → 14 + 20 − 1 = 33 → × 150% = 49
      BattleState s = battle(List.of(student(FIRE, 20)), List.of(monster(FROST, 1)));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      Hit hit =
          hits(ENGINE.command(s, 0, new CastSpell("FIRE_1", 1), new ScriptedRandom())).getFirst();

      assertThat(hit.damage()).isEqualTo(49);
    }

    @Test
    void 전체_마법은_살아_있는_적_모두에게() {
      BattleState s = battle(List.of(student(20)), List.of(monster(1), monster(1)));
      ENGINE.start(s, new ScriptedRandom(0, 0, 0));

      List<BattleEvent> events =
          ENGINE.command(s, 0, new CastSpell("FIRE_3", null), new ScriptedRandom());

      assertThat(events.getFirst()).isEqualTo(new SpellCast(0, "FIRE_3", 12));
      assertThat(hits(events)).extracting(Hit::target).containsExactly(1, 2);
    }
  }

  @Nested
  class 아이템 {

    @Test
    void 아군_HP를_최대치까지만_회복한다() {
      BattleUnit hurt =
          BattleUnit.student(
              "루미", FROST, new StatBlock(60, 20, 10, 10, 6, 20), 30, 5, List.of(FIRE_1));
      BattleState s = battle(List.of(hurt), List.of(monster(1)));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      List<BattleEvent> events =
          ENGINE.command(s, 0, new UseItem("HP_POTION", 50, 20, 0), new ScriptedRandom());

      assertThat(events).containsExactly(new ItemUsed(0, 0, "HP_POTION", 30, 15));
      assertThat(s.unit(0).hp()).isEqualTo(60);
      assertThat(s.unit(0).mp()).isEqualTo(20);
    }

    @Test
    void 효과가_없으면_턴을_쓰지_않고_거절한다() {
      // HP 가득, MP는 줄었지만 HP 물약 → 효과 없음. MP 물약이면 효과 있음
      BattleUnit full =
          BattleUnit.student(
              "루미", FROST, new StatBlock(60, 20, 10, 10, 6, 20), 60, 5, List.of(FIRE_1));
      BattleState s = battle(List.of(full), List.of(monster(1)));
      ENGINE.start(s, new ScriptedRandom(0, 0));
      int turn = s.turn();

      assertRejected(
          () -> ENGINE.command(s, 0, new UseItem("HP_POTION", 50, 0, 0), new ScriptedRandom()),
          ErrorCode.ITEM_NO_EFFECT);
      assertThat(s.turn()).isEqualTo(turn);
      assertThat(s.actorId()).isZero();

      ENGINE.command(s, 0, new UseItem("MP_POTION", 0, 20, 0), new ScriptedRandom());
      assertThat(s.unit(0).mp()).isEqualTo(20);
    }

    @Test
    void 적에게는_쓸_수_없다() {
      BattleState s = battle(List.of(student(20)), List.of(monster(1)));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      assertRejected(
          () -> ENGINE.command(s, 0, new UseItem("HP_POTION", 50, 0, 1), new ScriptedRandom()),
          ErrorCode.BATTLE_INVALID_TARGET);
    }
  }

  @Nested
  class 도망 {

    BattleState evenSpeed(boolean fleeable) {
      BattleState s = BattleState.of(List.of(student(10)), List.of(monster(10)), fleeable);
      ENGINE.start(s, new ScriptedRandom(0, 0));
      return s;
    }

    @Test
    void 난수가_성공률보다_작으면_성공하고_보상_없이_끝난다() {
      BattleState s = evenSpeed(true); // spd 같음 → 50%

      List<BattleEvent> events = ENGINE.command(s, 0, new Flee(), new ScriptedRandom(49));

      assertThat(events)
          .containsExactly(new FleeAttempt(0, 50, true), new Ended(Status.FLED, null));
      assertThat(s.status()).isEqualTo(Status.FLED);
      assertThat(s.actorId()).isNull();
    }

    @Test
    void 난수가_성공률과_같으면_실패하고_턴만_쓴다() {
      BattleState s = evenSpeed(true);

      List<BattleEvent> events = ENGINE.command(s, 0, new Flee(), new ScriptedRandom(50));

      assertThat(events.getFirst()).isEqualTo(new FleeAttempt(0, 50, false));
      assertThat(hits(events)).extracting(Hit::actor).containsExactly(1);
      assertThat(s.status()).isEqualTo(Status.ONGOING);
    }

    @Test
    void 도망칠_수_없는_전투면_거부() {
      BattleState s = evenSpeed(false);

      assertRejected(
          () -> ENGINE.command(s, 0, new Flee(), new ScriptedRandom()),
          ErrorCode.BATTLE_CANNOT_FLEE);
    }

    @Test
    void 펫은_도망칠_수_없다() {
      BattleState s = battle(List.of(student(10), pet(10)), List.of(monster(10)));
      ENGINE.start(s, new ScriptedRandom(0, 0, 0));
      ENGINE.command(s, 0, new Attack(2), new ScriptedRandom());

      assertRejected(
          () -> ENGINE.command(s, 1, new Flee(), new ScriptedRandom()),
          ErrorCode.BATTLE_CANNOT_FLEE);
    }
  }

  @Nested
  class 몬스터_AI {

    BattleState withCaster() {
      BattleUnit caster =
          BattleUnit.monster(
              "EMBER_NEWT",
              FIRE,
              new StatBlock(999, 0, 10, 4, 3, 50),
              List.of(EMBER),
              0,
              0,
              List.of());
      return battle(List.of(student(25)), List.of(caster));
    }

    @Test
    void 마법이_있으면_33퍼센트_확률로_마법() {
      BattleState s = withCaster();

      // 게이지 0, 0 → 판정 32(<33) → 마법 0번 → 대상 0번
      List<BattleEvent> events = ENGINE.start(s, new ScriptedRandom(0, 0, 32, 0, 0));

      assertThat(events.getFirst()).isEqualTo(new SpellCast(1, "EMBER", 0));
      assertThat(((Hit) events.get(1)).spellCode()).isEqualTo("EMBER");
    }

    @Test
    void 판정이_33_이상이면_때리기() {
      BattleState s = withCaster();

      List<BattleEvent> events = ENGINE.start(s, new ScriptedRandom(0, 0, 33));

      assertThat(((Hit) events.getFirst()).spellCode()).isNull();
    }

    @Test
    void 대상은_살아_있는_아군_중_무작위() {
      BattleState s = battle(List.of(student(1), pet(1)), List.of(monster(50)));

      // 게이지 0, 0, 0 → 몬스터 마법 없음(판정 없음) → 대상 1번(펫)
      List<BattleEvent> events = ENGINE.start(s, new ScriptedRandom(0, 0, 0, 1));

      assertThat(((Hit) events.getFirst()).target()).isEqualTo(1);
    }
  }

  @Nested
  class 명령_검증 {

    BattleState started() {
      BattleState s = battle(List.of(student(20), pet(10)), List.of(monster(1), monster(1)));
      ENGINE.start(s, new ScriptedRandom(0, 0, 0, 0));
      return s;
    }

    @Test
    void 지금_차례가_아닌_유닛의_명령은_거부() {
      BattleState s = started();

      assertRejected(
          () -> ENGINE.command(s, 1, new Attack(2), new ScriptedRandom()),
          ErrorCode.BATTLE_NOT_YOUR_TURN);
      assertRejected(
          () -> ENGINE.command(s, 99, new Attack(2), new ScriptedRandom()),
          ErrorCode.BATTLE_NOT_YOUR_TURN);
    }

    @Test
    void 아군이나_없는_대상은_때릴_수_없다() {
      BattleState s = started();

      assertRejected(
          () -> ENGINE.command(s, 0, new Attack(1), new ScriptedRandom()),
          ErrorCode.BATTLE_INVALID_TARGET);
      assertRejected(
          () -> ENGINE.command(s, 0, new Attack(99), new ScriptedRandom()),
          ErrorCode.BATTLE_INVALID_TARGET);
      assertRejected(
          () -> ENGINE.command(s, 0, new CastSpell("FIRE_1", null), new ScriptedRandom()),
          ErrorCode.BATTLE_INVALID_TARGET);
    }

    @Test
    void 쓰러진_대상은_때릴_수_없다() {
      BattleUnit weak =
          BattleUnit.monster(
              "SNOW_HARE", FROST, new StatBlock(1, 0, 6, 5, 3, 1), List.of(), 6, 4, List.of());
      BattleState s = battle(List.of(student(20)), List.of(weak, monster(1)));
      ENGINE.start(s, new ScriptedRandom(0, 0, 0));

      List<BattleEvent> events = ENGINE.command(s, 0, new Attack(1), new ScriptedRandom());

      assertThat(events).contains(new Defeated(1));
      assertRejected(
          () -> ENGINE.command(s, 0, new Attack(1), new ScriptedRandom()),
          ErrorCode.BATTLE_INVALID_TARGET);
    }

    @Test
    void MP가_모자라면_거부하고_상태는_그대로() {
      BattleUnit tired =
          BattleUnit.student(
              "루미", FROST, new StatBlock(60, 20, 10, 10, 6, 20), 60, 2, List.of(FIRE_1));
      BattleState s = battle(List.of(tired), List.of(monster(1)));
      ENGINE.start(s, new ScriptedRandom(0, 0));

      assertRejected(
          () -> ENGINE.command(s, 0, new CastSpell("FIRE_1", 1), new ScriptedRandom()),
          ErrorCode.BATTLE_NOT_ENOUGH_MP);
      assertThat(s.unit(0).mp()).isEqualTo(2);
      assertThat(s.turn()).isZero();
      assertThat(s.actorId()).isEqualTo(0);
    }

    @Test
    void 배우지_않은_마법은_거부() {
      BattleState s = started();

      assertRejected(
          () -> ENGINE.command(s, 0, new CastSpell("FIRE_2", 2), new ScriptedRandom()),
          ErrorCode.BATTLE_UNKNOWN_SPELL);
    }

    @Test
    void 끝난_전투의_명령은_거부() {
      BattleState s = battle(List.of(student(10)), List.of(monster(10)));
      ENGINE.start(s, new ScriptedRandom(0, 0));
      ENGINE.command(s, 0, new Flee(), new ScriptedRandom(0));

      assertRejected(
          () -> ENGINE.command(s, 0, new Attack(1), new ScriptedRandom()),
          ErrorCode.BATTLE_NOT_ONGOING);
    }

    @Test
    void 펫_스킬은_쓴_뒤_자기_차례_2번이_지나야_다시_쓴다() {
      // 셋 다 spd 10 → 매 바퀴 학생 → 펫 → 몬스터
      BattleState s = battle(List.of(student(10), pet(10)), List.of(monster(10)));
      ENGINE.start(s, new ScriptedRandom(0, 0, 0));

      ENGINE.command(s, 0, new Attack(2), new ScriptedRandom());
      ENGINE.command(s, 1, new CastSpell("CLAW", 2), new ScriptedRandom());

      ENGINE.command(s, 0, new Attack(2), new ScriptedRandom());
      assertRejected(
          () -> ENGINE.command(s, 1, new CastSpell("CLAW", 2), new ScriptedRandom()),
          ErrorCode.BATTLE_SPELL_COOLDOWN);
      ENGINE.command(s, 1, new Attack(2), new ScriptedRandom());

      ENGINE.command(s, 0, new Attack(2), new ScriptedRandom());
      assertThat(ENGINE.command(s, 1, new CastSpell("CLAW", 2), new ScriptedRandom()).getFirst())
          .isEqualTo(new SpellCast(1, "CLAW", 0));
    }

    @Test
    void 이미_시작한_전투는_다시_시작할_수_없다() {
      BattleState s = started();

      assertThatThrownBy(() -> ENGINE.start(s, new ScriptedRandom()))
          .isInstanceOf(IllegalStateException.class);
    }
  }

  @Nested
  class 승패와_보상 {

    @Test
    void 적을_모두_쓰러뜨리면_승리하고_경험치_별가루_합과_드랍을_받는다() {
      BattleUnit newt =
          BattleUnit.monster(
              "EMBER_NEWT",
              FIRE,
              new StatBlock(1, 0, 7, 4, 3, 1),
              List.of(),
              6,
              4,
              List.of(new Drop("HP_POTION", 10)));
      BattleUnit bat =
          BattleUnit.monster(
              "ASH_BAT",
              FIRE,
              new StatBlock(1, 0, 9, 6, 3, 1),
              List.of(),
              9,
              5,
              List.of(new Drop("MP_POTION", 10)));
      BattleState s = battle(List.of(student(20)), List.of(newt, bat));
      ENGINE.start(s, new ScriptedRandom(0, 0, 0));

      ENGINE.command(s, 0, new Attack(1), new ScriptedRandom());
      // 피해 난수 10(100%) → 드랍 판정: 9 < 10 성공, 10 < 10 실패
      List<BattleEvent> events = ENGINE.command(s, 0, new Attack(2), new ScriptedRandom(10, 9, 10));

      Rewards rewards = new Rewards(15, 9, List.of("HP_POTION"));
      assertThat(events).endsWith(new Defeated(2), new Ended(Status.WON, rewards));
      assertThat(s.status()).isEqualTo(Status.WON);
      assertThat(s.rewards()).isEqualTo(rewards);
      assertThat(s.actorId()).isNull();
    }

    @Test
    void 학생이_쓰러지면_패배하고_보상_없음() {
      BattleUnit fragile =
          BattleUnit.student("루미", FROST, new StatBlock(60, 20, 10, 10, 6, 10), 1, 20, List.of());
      BattleState s = battle(List.of(fragile), List.of(monster(20)));

      List<BattleEvent> events = ENGINE.start(s, new ScriptedRandom(0, 0));

      assertThat(events).endsWith(new Defeated(0), new Ended(Status.LOST, null));
      assertThat(s.status()).isEqualTo(Status.LOST);
      assertThat(s.rewards()).isNull();
      assertThat(s.actorId()).isNull();
    }

    @Test
    void 펫이_쓰러져도_학생이_살아_있으면_계속되고_쓰러진_펫은_차례가_오지_않는다() {
      BattleUnit fragilePet =
          BattleUnit.pet("EMBER_FOX", FIRE, new StatBlock(50, 0, 8, 8, 5, 10), 1, List.of());
      BattleState s = battle(List.of(student(10), fragilePet), List.of(monster(50)));

      // 게이지 0, 0, 0 → 몬스터 첫 공격 대상 1번(펫)
      List<BattleEvent> events = ENGINE.start(s, new ScriptedRandom(0, 0, 0, 1));

      assertThat(events).contains(new Defeated(1));
      assertThat(s.status()).isEqualTo(Status.ONGOING);
      assertThat(s.actorId()).isEqualTo(0);
      ENGINE.command(s, 0, new Attack(2), new ScriptedRandom());
      assertThat(s.actorId()).isNotEqualTo(1);
    }
  }

  @Nested
  class 재현성 {

    static BattleState fullParty() {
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
      return battle(List.of(student(FROST, 12), pet(11)), List.of(caster, bat));
    }

    /** 학생은 MP가 있으면 서리 숨결, 없으면 때리기. 펫은 스킬이 되면 스킬. 첫 번째 살아 있는 적을 노린다 */
    static BattleAction choose(BattleState s, int actor) {
      int target =
          s.units().stream()
              .filter(u -> u.side() == BattleUnit.Side.ENEMY && u.isAlive())
              .findFirst()
              .orElseThrow()
              .id();
      BattleUnit me = s.unit(actor);
      if (me.kind() == BattleUnit.Kind.STUDENT && me.mp() >= 3)
        return new CastSpell("FROST_1", target);
      if (me.kind() == BattleUnit.Kind.PET && me.cooldown("CLAW") == 0) {
        return new CastSpell("CLAW", target);
      }
      return new Attack(target);
    }

    /** saveEveryCommand면 명령마다 난수 상태를 꺼내 새 SeededRandom으로 이어 간다 (DB 저장·복원 흉내) */
    static List<BattleEvent> playOut(long seed, boolean saveEveryCommand) {
      BattleState s = fullParty();
      SeededRandom rnd = new SeededRandom(seed);
      List<BattleEvent> all = new ArrayList<>(ENGINE.start(s, rnd));
      for (int i = 0; s.status() == Status.ONGOING; i++) {
        assertThat(i).as("전투가 끝나야 한다").isLessThan(200);
        if (saveEveryCommand) rnd = new SeededRandom(rnd.state());
        all.addAll(ENGINE.command(s, s.actorId(), choose(s, s.actorId()), rnd));
      }
      return all;
    }

    @Test
    void 같은_시드와_같은_명령이면_같은_결과() {
      List<BattleEvent> first = playOut(42, false);

      assertThat(playOut(42, false)).isEqualTo(first);
      assertThat(first.getLast()).isInstanceOf(Ended.class);
    }

    @Test
    void 명령마다_난수_상태를_저장했다_복원해도_결과가_같다() {
      assertThat(playOut(42, true)).isEqualTo(playOut(42, false));
      assertThat(playOut(7, true)).isEqualTo(playOut(7, false));
    }

    @Test
    void 엔진은_주입한_난수만_쓴다() {
      // 같은 난수열이면 다른 엔진 인스턴스·다른 시각에도 같은 결과 (전역 Random·시계를 쓰지 않음)
      RandomProvider a = new SeededRandom(99);
      RandomProvider b = new SeededRandom(99);
      BattleState s1 = fullParty();
      BattleState s2 = fullParty();

      assertThat(new BattleEngine(BattleRule.defaults()).start(s1, a))
          .isEqualTo(new BattleEngine(BattleRule.defaults()).start(s2, b));
      assertThat(s1.actorId()).isEqualTo(s2.actorId());
    }
  }

  @Nested
  class 편성 {

    @Test
    void 아군_첫_번째는_학생이고_적은_1에서_3마리() {
      assertThatThrownBy(() -> battle(List.of(pet(10)), List.of(monster(10))))
          .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> battle(List.of(student(10)), List.of()))
          .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() ->
              battle(List.of(student(10)), List.of(monster(1), monster(1), monster(1), monster(1))))
          .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(
              () -> battle(List.of(student(10), pet(1), pet(1), pet(1)), List.of(monster(1))))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 쓰러진_유닛으로는_시작할_수_없고_실패해도_다른_유닛은_다시_쓸_수_있다() {
      BattleUnit fainted =
          BattleUnit.pet("EMBER_FOX", FIRE, new StatBlock(50, 0, 8, 8, 5, 10), 0, List.of());
      BattleUnit me = student(10);
      BattleUnit enemy = monster(1);

      assertThatThrownBy(() -> battle(List.of(me, fainted), List.of(enemy)))
          .isInstanceOf(IllegalArgumentException.class);
      // 쓰러진 펫을 빼고 다시 편성 (서비스가 재시도하는 상황)
      assertThat(battle(List.of(me), List.of(enemy)).units()).hasSize(2);
    }

    @Test
    void id는_아군부터_편성_순서() {
      BattleState s = battle(List.of(student(10), pet(10)), List.of(monster(1), monster(1)));

      assertThat(s.units()).extracting(BattleUnit::id).containsExactly(0, 1, 2, 3);
      assertThat(s.units())
          .extracting(BattleUnit::side)
          .containsExactly(
              BattleUnit.Side.ALLY,
              BattleUnit.Side.ALLY,
              BattleUnit.Side.ENEMY,
              BattleUnit.Side.ENEMY);
    }
  }
}
