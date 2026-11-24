package com.novarium.pet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.common.random.RandomProvider;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.StatBlock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** 펫 규칙 (docs/03 §6) */
class PetTest {

  static final PetRule RULE = PetRule.defaults();
  static final GrowthRule GROWTH = GrowthRule.defaults();

  /** 2026-11-24 12:00 KST */
  static final Instant T0 = Instant.parse("2026-11-24T03:00:00Z");

  static Instant at(Duration d) {
    return T0.plus(d);
  }

  /** 넣은 값을 차례로 돌려주는 난수 */
  static RandomProvider script(int... values) {
    Deque<Integer> q = new ArrayDeque<>();
    for (int v : values) q.add(v);
    return bound -> {
      int v = q.isEmpty() ? 0 : q.poll();
      if (v >= bound) throw new IllegalStateException(v + " >= " + bound);
      return v;
    };
  }

  static Pet hatched(Species species) {
    Pet pet = Pet.adopt(1L, species, T0, RULE);
    pet.hatch(at(RULE.hatchDelay()), RULE);
    return pet;
  }

  /** 6시간마다(배고픔 -30) 먹여 애정을 target까지 올린다. 마지막으로 먹인 시각을 돌려준다 */
  static Instant feedUntilAffection(Pet pet, int target, Instant from) {
    Instant t = from;
    while (pet.getAffection() < target) {
      t = t.plus(Duration.ofHours(6));
      pet.feed(t, RULE);
    }
    return t;
  }

  static void assertError(Runnable action, ErrorCode code) {
    assertThatThrownBy(action::run)
        .isInstanceOf(BusinessException.class)
        .extracting("errorCode")
        .isEqualTo(code);
  }

  @Nested
  class 입양과_부화 {

    @Test
    void 알로_시작하고_10분_뒤에_부화할_수_있다() {
      Pet pet = Pet.adopt(1L, Species.PIKO, T0, RULE);
      assertThat(pet.getStage()).isEqualTo(PetStage.EGG);
      assertThat(pet.getLevel()).isEqualTo(1);
      assertThat(pet.hatchAt(RULE)).isEqualTo(at(Duration.ofMinutes(10)));

      assertError(
          () -> pet.hatch(at(Duration.ofMinutes(9).plusSeconds(59)), RULE),
          ErrorCode.PET_NOT_READY);
      assertThat(pet.getStage()).isEqualTo(PetStage.EGG);

      pet.hatch(at(Duration.ofMinutes(10)), RULE);
      assertThat(pet.getStage()).isEqualTo(PetStage.BABY);
      assertThat(pet.getHp()).as("부화하면 HP 가득").isEqualTo(pet.battleStats(RULE).maxHp());
      assertError(() -> pet.hatch(at(Duration.ofHours(1)), RULE), ErrorCode.PET_ALREADY_HATCHED);
    }

    @Test
    void 알일_때는_먹이_쓰다듬기_훈련을_할_수_없다() {
      Pet egg = Pet.adopt(1L, Species.MOCHI, T0, RULE);
      assertError(() -> egg.feed(T0, RULE), ErrorCode.PET_NOT_HATCHED);
      assertError(() -> egg.pat(T0, RULE), ErrorCode.PET_NOT_HATCHED);
      assertError(() -> egg.checkTrainable(T0, RULE), ErrorCode.PET_NOT_HATCHED);
    }
  }

  @Nested
  class 배고픔 {

    @Test
    void 알은_배고프지_않고_부화한_뒤로_1시간에_5씩_준다() {
      Pet egg = Pet.adopt(1L, Species.PIKO, T0, RULE);
      assertThat(egg.hungerAt(at(Duration.ofDays(3)), RULE)).isEqualTo(100);

      Pet pet = hatched(Species.PIKO);
      Instant hatchedAt = at(RULE.hatchDelay());
      assertThat(pet.hungerAt(hatchedAt.plus(Duration.ofMinutes(59)), RULE)).isEqualTo(100);
      assertThat(pet.hungerAt(hatchedAt.plus(Duration.ofHours(1)), RULE)).isEqualTo(95);
      assertThat(pet.hungerAt(hatchedAt.plus(Duration.ofHours(25)), RULE)).as("0 아래로 안 감").isZero();
    }

    @Test
    void 먹이는_배고픔_30_애정_2를_올리고_100에서_자른다() {
      Pet pet = hatched(Species.PIKO);
      Instant hatchedAt = at(RULE.hatchDelay());

      pet.feed(hatchedAt.plus(Duration.ofHours(10)), RULE); // 50 → 80
      assertThat(pet.hungerAt(hatchedAt.plus(Duration.ofHours(10)), RULE)).isEqualTo(80);
      assertThat(pet.getAffection()).isEqualTo(2);

      pet.feed(hatchedAt.plus(Duration.ofHours(10)), RULE); // 80 → 100 (110에서 자름)
      assertThat(pet.hungerAt(hatchedAt.plus(Duration.ofHours(10)), RULE)).isEqualTo(100);
    }

    @Test
    void 배가_가득_차_있으면_먹지_않는다() {
      Pet pet = hatched(Species.PIKO);
      assertError(() -> pet.feed(at(Duration.ofMinutes(30)), RULE), ErrorCode.PET_FULL);
      assertThat(pet.getAffection()).as("먹이로 애정을 공짜로 올릴 수 없다").isZero();
    }

    @Test
    void 가득_찬_뒤에는_기준_시각이_지금으로_옮겨진다() {
      Pet pet = hatched(Species.PIKO);
      Instant hatchedAt = at(RULE.hatchDelay());
      pet.feed(hatchedAt.plus(Duration.ofMinutes(90)), RULE); // 95 → 100
      // 가득 찼으므로 기준 시각을 먹인 때로 → 그로부터 1시간 뒤 95
      assertThat(pet.hungerAt(hatchedAt.plus(Duration.ofMinutes(149)), RULE)).isEqualTo(100);
      assertThat(pet.hungerAt(hatchedAt.plus(Duration.ofMinutes(150)), RULE)).isEqualTo(95);
    }
  }

  @Nested
  class 쓰다듬기 {

    @Test
    void 하루_10번까지_애정_1씩() {
      Pet pet = hatched(Species.MOCHI);
      Instant now = at(Duration.ofHours(1));
      for (int i = 0; i < 10; i++) pet.pat(now, RULE);
      assertThat(pet.getAffection()).isEqualTo(10);
      assertThat(pet.patsLeft(now, RULE)).isZero();
      assertError(() -> pet.pat(now, RULE), ErrorCode.PET_DAILY_LIMIT);
      assertThat(pet.getAffection()).isEqualTo(10);
    }

    @Test
    void 하루는_한국_시간_04시에_바뀐다() {
      Pet pet = hatched(Species.MOCHI);
      // 2026-11-25 03:59 KST = 11-24 18:59Z (아직 11-24의 하루)
      Instant before = Instant.parse("2026-11-24T18:59:00Z");
      for (int i = 0; i < 10; i++) pet.pat(before, RULE);
      assertError(() -> pet.pat(before, RULE), ErrorCode.PET_DAILY_LIMIT);

      Instant after = Instant.parse("2026-11-24T19:00:00Z"); // 11-25 04:00 KST
      assertThat(pet.patsLeft(after, RULE)).isEqualTo(10);
      pet.pat(after, RULE);
      assertThat(pet.patsLeft(after, RULE)).isEqualTo(9);
    }
  }

  @Nested
  class 훈련 {

    @Test
    void 성공하면_2에서_5_오르고_원소_특기는_1_더() {
      Pet piko = hatched(Species.PIKO); // 특기 STR
      Instant now = at(Duration.ofHours(1));

      // 실패 판정 50 (≥10 → 성공), 상승량 between(2,5) → nextInt(4)=3 → 5
      PetTraining str = piko.train(PetStat.STR, now, RULE, script(50, 3));
      assertThat(str.success()).isTrue();
      assertThat(str.gained()).isEqualTo(6);
      assertThat(piko.getStr()).isEqualTo(6);

      PetTraining agi = piko.train(PetStat.AGI, now, RULE, script(50, 0));
      assertThat(agi.gained()).isEqualTo(2);
      assertThat(piko.getAgi()).isEqualTo(2);
    }

    @Test
    void 실패는_10퍼센트_애정_50_이상이면_5퍼센트() {
      Pet pet = hatched(Species.MOCHI);
      Instant now = at(Duration.ofHours(1));

      PetTraining fail = pet.train(PetStat.MAG, now, RULE, script(9));
      assertThat(fail.success()).isFalse();
      assertThat(fail.gained()).isZero();
      assertThat(pet.getMag()).isZero();
      assertThat(pet.train(PetStat.MAG, now, RULE, script(10, 0)).success()).isTrue();

      Instant later = feedUntilAffection(pet, 50, now);
      assertThat(pet.getAffection()).isEqualTo(50);
      assertThat(pet.train(PetStat.MAG, later, RULE, script(4)).success()).isFalse();
      assertThat(pet.train(PetStat.MAG, later, RULE, script(5, 0)).success()).isTrue();
    }

    @Test
    void 배고픔이_20_미만이면_훈련할_수_없다() {
      Pet pet = hatched(Species.PIKO);
      Instant hatchedAt = at(RULE.hatchDelay());
      pet.checkTrainable(hatchedAt.plus(Duration.ofHours(16)), RULE); // 20
      assertError(
          () -> pet.checkTrainable(hatchedAt.plus(Duration.ofHours(17)), RULE), // 15
          ErrorCode.PET_TOO_HUNGRY);
    }

    @Test
    void 능력치는_999에서_자른다() {
      Pet pet = hatched(Species.PIKO);
      Instant now = at(Duration.ofHours(1));
      for (int i = 0; i < 200; i++) pet.train(PetStat.STR, now, RULE, script(50, 3));
      assertThat(pet.getStr()).isEqualTo(RULE.maxStat());
    }
  }

  @Nested
  class 성장 {

    @Test
    void 능력치_합_60과_애정_50을_채우면_성체가_된다() {
      Pet pet = hatched(Species.PIKO);
      Instant now = at(Duration.ofHours(1));
      for (int i = 0; i < 10; i++) pet.train(PetStat.STR, now, RULE, script(50, 3)); // 60
      assertThat(pet.getStage()).as("애정이 모자람").isEqualTo(PetStage.BABY);

      Instant later = feedUntilAffection(pet, 48, now);
      assertThat(pet.getStage()).isEqualTo(PetStage.BABY);
      boolean grew = pet.feed(later.plus(Duration.ofHours(6)), RULE); // 50
      assertThat(grew).isTrue();
      assertThat(pet.getStage()).isEqualTo(PetStage.ADULT);
      assertThat(pet.feed(later.plus(Duration.ofHours(12)), RULE)).as("이미 성체").isFalse();
    }

    @Test
    void 경험치로_레벨이_오르되_학생_레벨을_넘지_못한다() {
      Pet pet = hatched(Species.MOCHI);
      int levels = pet.gainExp(10_000, 3, GROWTH, RULE);
      assertThat(levels).isEqualTo(2);
      assertThat(pet.getLevel()).isEqualTo(3);
      assertThat(pet.getHp()).as("레벨이 오르면 HP 가득").isEqualTo(pet.battleStats(RULE).maxHp());

      // 학생이 레벨을 올리면 쌓인 경험치로 따라 오른다
      assertThat(pet.gainExp(0, 5, GROWTH, RULE)).isEqualTo(2);
    }

    @Test
    void 이긴_전투에_살아_있었으면_경험치와_애정을_받고_남은_HP를_저장한다() {
      Pet pet = hatched(Species.PIKO);
      int levels = pet.endBattle(17, true, 20, 5, GROWTH, RULE);
      assertThat(levels).as("Lv1→2는 20").isEqualTo(1);
      assertThat(pet.getLevel()).isEqualTo(2);
      assertThat(pet.getHp()).as("레벨이 오르면 가득").isEqualTo(pet.battleStats(RULE).maxHp());
      assertThat(pet.getAffection()).isEqualTo(1);

      assertThat(pet.endBattle(10, true, 5, 5, GROWTH, RULE)).isZero();
      assertThat(pet.getHp()).isEqualTo(10);
    }

    @Test
    void 쓰러진_펫은_경험치를_못_받고_HP_1로_깨어난다() {
      Pet pet = hatched(Species.MOCHI);
      assertThat(pet.endBattle(0, true, 100, 5, GROWTH, RULE)).isZero();
      assertThat(pet.getExp()).isZero();
      assertThat(pet.getAffection()).isZero();
      assertThat(pet.getHp()).isEqualTo(1);

      pet.endBattle(0, false, 0, 5, GROWTH, RULE); // 진 전투
      assertThat(pet.getHp()).isEqualTo(1);
    }

    @Test
    void 쓰러진_펫은_배가_불러도_먹이로_HP를_채울_수_있다() {
      Pet pet = hatched(Species.PIKO);
      Instant now = at(Duration.ofMinutes(20));
      pet.endBattle(0, false, 0, 5, GROWTH, RULE);
      assertThat(pet.getHp()).isEqualTo(1);
      assertThat(pet.hungerAt(now, RULE)).as("배는 가득").isEqualTo(100);

      pet.feed(now, RULE);
      assertThat(pet.getHp()).isEqualTo(pet.battleStats(RULE).maxHp());
      assertError(() -> pet.feed(now, RULE), ErrorCode.PET_FULL);
    }

    @Test
    void 성체의_스킬_위력은_1_5배() {
      assertThat(RULE.skillPower(Species.PIKO, PetStage.BABY)).isEqualTo(15);
      assertThat(RULE.skillPower(Species.PIKO, PetStage.ADULT)).isEqualTo(22);
      assertThat(RULE.skillPower(Species.MOCHI, PetStage.ADULT)).isEqualTo(21);
    }

    @Test
    void 전투_능력치_변환() {
      Pet pet = hatched(Species.PIKO);
      Instant now = at(Duration.ofHours(1));
      pet.train(PetStat.STR, now, RULE, script(50, 2)); // 4 + 특기 1 = str 5
      pet.train(PetStat.AGI, now, RULE, script(50, 3)); // agi 5
      pet.train(PetStat.MAG, now, RULE, script(50, 2)); // mag 4

      StatBlock s = pet.battleStats(RULE);
      // maxHp = 40 + 1×6 + 5, atk = 5 + 1 + 5/2, mag = 5 + 1 + 4/2, def = 4 + 1, spd = 8 + 5/2
      assertThat(s).isEqualTo(new StatBlock(51, 0, 8, 8, 5, 10));
    }
  }
}
