package com.novarium.pet.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;

/**
 * 펫 수치 (docs/03 §6, game-balance.yml balance.pet). 잘못된 값이면 서버 시작 때 실패한다.
 *
 * @param maxPets 학생당 최대. 종마다 1마리(DB UNIQUE)라 종 수 이상이어야 한다 (MVP 2종 = 2)
 * @param hungerInterval 이 간격마다 배고픔이 hungerDecay씩 준다 (부화한 뒤부터)
 * @param minHunger 이보다 배고프면(작으면) 훈련 불가
 * @param dayResetHour 쓰다듬기 '하루'가 바뀌는 시각 (zone 기준, 일일 퀘스트와 같은 04시)
 * @param trainFailPct 훈련 실패 확률(%). 애정 highAffection 이상이면 trainFailPctHighAffection
 * @param adultStatSum BABY → ADULT: str+agi+mag 합 하한 (그리고 adultAffection 이상)
 * @param hpBase 전투 변환 (docs/03 §6.2): maxHp = hpBase + level×hpPerLevel + str
 * @param maxParty 전투에 데려가는 펫 수 상한 (아군은 학생 1 + 펫 최대 2, BattleState.MAX_ALLIES)
 * @param skills 종별 스킬 (§6.4). 쿨타임 skillCooldown, 성체는 위력 × adultSkillPct%
 * @param battleWinAffection 이긴 전투에 살아 있던 펫의 애정 상승 (§6.1)
 */
public record PetRule(
    Duration hatchDelay,
    int maxPets,
    int maxHunger,
    Duration hungerInterval,
    int hungerDecay,
    int minHunger,
    int feedHunger,
    int feedAffection,
    int maxAffection,
    int dailyPats,
    int patAffection,
    int dayResetHour,
    String zone,
    int trainEnergy,
    int trainGainMin,
    int trainGainMax,
    int specialtyBonus,
    int trainFailPct,
    int trainFailPctHighAffection,
    int highAffection,
    int adultStatSum,
    int adultAffection,
    int maxStat,
    int hpBase,
    int hpPerLevel,
    int atkBase,
    int magBase,
    int defBase,
    int spdBase,
    int maxParty,
    Map<Species, PetSkill> skills,
    int skillCooldown,
    int adultSkillPct,
    int battleWinAffection) {

  /** V8 ck_pet_* 제약과 같은 상한 */
  public static final int DB_MAX_HUNGER = 100;

  public static final int DB_MAX_AFFECTION = 100;
  public static final int DB_MAX_STAT = 999;

  public PetRule {
    Objects.requireNonNull(hatchDelay, "hatch-delay");
    Objects.requireNonNull(hungerInterval, "hunger-interval");
    skills = Map.copyOf(Objects.requireNonNull(skills, "skills"));
    for (Species s : Species.values()) {
      if (!skills.containsKey(s)) throw new IllegalArgumentException("스킬이 없는 종: " + s);
    }
    ZoneId.of(Objects.requireNonNull(zone, "zone"));
    boolean valid =
        !hatchDelay.isNegative()
            // 실제 상한은 DB UNIQUE(student_id, species)(종마다 1마리)가 보장한다. 종 수보다 작게 잡으면 동시 입양을
            // DB가 막지 못하므로(앱의 개수 확인만 남음) 허용하지 않는다
            && maxPets >= Species.values().length
            && maxHunger >= 1
            && maxHunger <= DB_MAX_HUNGER
            && hungerInterval.toMillis() >= 1
            && hungerDecay >= 0
            && minHunger >= 0
            && minHunger <= maxHunger
            && feedHunger >= 1
            && feedAffection >= 0
            && maxAffection >= 1
            && maxAffection <= DB_MAX_AFFECTION
            && dailyPats >= 1
            && patAffection >= 0
            && dayResetHour >= 0
            && dayResetHour <= 23
            // 기력 비용이 0이면 학생 행이 안 바뀌어 @Version이 동시 훈련을 막지 못한다
            && trainEnergy >= 1
            && trainGainMin >= 1
            && trainGainMax >= trainGainMin
            && specialtyBonus >= 0
            && trainFailPct >= 0
            && trainFailPct <= 100
            && trainFailPctHighAffection >= 0
            && trainFailPctHighAffection <= 100
            && highAffection <= maxAffection
            && adultStatSum >= 0
            && adultAffection <= maxAffection
            && maxStat >= 1
            && maxStat <= DB_MAX_STAT
            && maxParty >= 0
            && maxParty <= 2
            && skillCooldown >= 0
            && adultSkillPct >= 100
            && battleWinAffection >= 0;
    if (!valid) throw new IllegalArgumentException("펫 수치가 올바르지 않습니다");
  }

  /** docs/03 §6과 같은 값 (단위 테스트용, 실제 값은 game-balance.yml) */
  public static PetRule defaults() {
    return new PetRule(
        Duration.ofMinutes(10),
        2,
        100,
        Duration.ofHours(1),
        5,
        20,
        30,
        2,
        100,
        10,
        1,
        4,
        "Asia/Seoul",
        10,
        2,
        5,
        1,
        10,
        5,
        50,
        60,
        50,
        999,
        40,
        6,
        5,
        5,
        4,
        8,
        2,
        Map.of(
            Species.PIKO, new PetSkill("FLAME_CLAW", 15),
            Species.MOCHI, new PetSkill("FROST_FEATHER", 14)),
        2,
        150,
        1);
  }

  /** 이 펫 단계의 스킬 위력 (성체는 adultSkillPct%, 내림) */
  public int skillPower(Species species, PetStage stage) {
    int power = skills.get(species).power();
    return stage == PetStage.ADULT ? power * adultSkillPct / 100 : power;
  }

  /** now가 속한 '하루' (zone 기준 dayResetHour에 바뀜) */
  public LocalDate dayOf(Instant now) {
    return now.atZone(ZoneId.of(zone)).minusHours(dayResetHour).toLocalDate();
  }

  public int failPct(int affection) {
    return affection >= highAffection ? trainFailPctHighAffection : trainFailPct;
  }
}
