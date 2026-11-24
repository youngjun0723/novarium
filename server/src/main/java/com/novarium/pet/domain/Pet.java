package com.novarium.pet.domain;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.common.random.RandomProvider;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.StatBlock;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학생의 펫 (docs/03 §6). 규칙은 이 엔티티의 메서드에 두고 서비스는 부르기만 한다.
 *
 * <p>배고픔은 기력처럼 "저장 값 + 경과 시간"으로 계산한다 (스케줄러 없음). 바꾸기 직전에만 경과분을 저장 값에 반영한다.
 */
@Entity
@Table(name = "pet")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pet {

  /** 상한에 걸린 동안에도 쌓이는 경험치가 int를 넘지 않게 (학생과 같은 값) */
  static final int MAX_STORED_EXP = 9_999_999;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "student_id", nullable = false)
  private Long studentId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Species species;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private PetStage stage;

  @Column(nullable = false)
  private int hunger;

  @Column(name = "hunger_updated_at", nullable = false)
  private Instant hungerUpdatedAt;

  @Column(nullable = false)
  private int affection;

  @Column(nullable = false)
  private int str;

  @Column(nullable = false)
  private int agi;

  @Column(nullable = false)
  private int mag;

  @Column(nullable = false)
  private int level;

  @Column(nullable = false)
  private int exp;

  @Column(nullable = false)
  private int hp;

  /** 전투 동행 (M6-2) */
  @Column(name = "in_party", nullable = false)
  private boolean inParty;

  @Column(name = "obtained_at", nullable = false)
  private Instant obtainedAt;

  /** 오늘(patDate) 쓰다듬은 횟수 */
  @Column(name = "pat_count", nullable = false)
  private int patCount;

  @Column(name = "pat_date")
  private LocalDate patDate;

  /** 낙관적 락: 같은 펫을 두 요청이 동시에 바꿔도 한쪽 변경이 사라지지 않게 */
  @Version private Long version;

  /** 돌봄소에서 알을 받는다 (무료 입양, 사용자 결정 2026-11-24) */
  public static Pet adopt(Long studentId, Species species, Instant now, PetRule rule) {
    Pet pet = new Pet();
    pet.studentId = studentId;
    pet.species = species;
    pet.stage = PetStage.EGG;
    pet.hunger = rule.maxHunger();
    pet.hungerUpdatedAt = now;
    pet.level = 1;
    pet.obtainedAt = now;
    return pet;
  }

  public boolean isHatched() {
    return stage != PetStage.EGG;
  }

  public Instant hatchAt(PetRule rule) {
    return obtainedAt.plus(rule.hatchDelay());
  }

  /** EGG → BABY. 알을 받은 지 hatchDelay가 지나야 한다. 부화한 순간부터 배고파진다 */
  public void hatch(Instant now, PetRule rule) {
    if (isHatched()) throw new BusinessException(ErrorCode.PET_ALREADY_HATCHED);
    if (now.isBefore(hatchAt(rule))) {
      throw new BusinessException(
          ErrorCode.PET_NOT_READY, Map.of("hatchAt", hatchAt(rule).toString()));
    }
    stage = PetStage.BABY;
    hunger = rule.maxHunger();
    hungerUpdatedAt = now;
    hp = battleStats(rule).maxHp();
  }

  /** now 시점의 배고픔 (저장 값 − 경과한 감소, 0 아래로 안 감). 알은 배고프지 않다. 상태를 바꾸지 않는다 */
  public int hungerAt(Instant now, PetRule rule) {
    if (!isHatched()) return hunger;
    return (int) Math.max(0, hunger - ticksSince(now, rule) * rule.hungerDecay());
  }

  /**
   * 먹이 1개 (재료 차감은 서비스가 같은 트랜잭션에서). 배고픔 +feedHunger, 애정 +feedAffection, HP 가득.
   *
   * <p>HP는 먹이로만 회복한다 (사용자 결정 2026-11-24: 쓰러진 펫이 HP 1에 갇히지 않게). 배도 부르고 HP도 가득이면 거절한다 — 먹이만 버리고 애정을
   * 쉽게 올리는 일을 막는다.
   *
   * @return 이번에 성체가 됐으면 true
   */
  public boolean feed(Instant now, PetRule rule) {
    requireHatched();
    int maxHp = battleStats(rule).maxHp();
    if (hungerAt(now, rule) >= rule.maxHunger() && hp >= maxHp) {
      throw new BusinessException(ErrorCode.PET_FULL);
    }
    settleHunger(now, rule);
    hunger = Math.min(rule.maxHunger(), hunger + rule.feedHunger());
    if (hunger >= rule.maxHunger()) hungerUpdatedAt = now;
    hp = maxHp;
    addAffection(rule.feedAffection(), rule);
    return growIfReady(rule);
  }

  /**
   * 쓰다듬기: 하루 dailyPats번, 애정 +patAffection.
   *
   * @return 이번에 성체가 됐으면 true
   */
  public boolean pat(Instant now, PetRule rule) {
    requireHatched();
    if (patsLeft(now, rule) <= 0) throw new BusinessException(ErrorCode.PET_DAILY_LIMIT);
    LocalDate today = rule.dayOf(now);
    patCount = today.equals(patDate) ? patCount + 1 : 1;
    patDate = today;
    addAffection(rule.patAffection(), rule);
    return growIfReady(rule);
  }

  public int patsLeft(Instant now, PetRule rule) {
    int used = rule.dayOf(now).equals(patDate) ? patCount : 0;
    return Math.max(0, rule.dailyPats() - used);
  }

  /** 훈련할 수 있는지 (기력을 쓰기 전에 서비스가 먼저 부른다) */
  public void checkTrainable(Instant now, PetRule rule) {
    requireHatched();
    if (hungerAt(now, rule) < rule.minHunger()) {
      throw new BusinessException(ErrorCode.PET_TOO_HUNGRY);
    }
  }

  /**
   * 훈련 (기력은 서비스가 학생에게서 뺀다). 실패 판정 → 상승량(+특기) 순서로 난수를 쓴다.
   *
   * @param random 테스트에서 고정 (CLAUDE.md)
   */
  public PetTraining train(PetStat stat, Instant now, PetRule rule, RandomProvider random) {
    checkTrainable(now, rule);
    if (random.nextInt(100) < rule.failPct(affection)) {
      return new PetTraining(false, stat, 0, false);
    }
    int gain = random.between(rule.trainGainMin(), rule.trainGainMax());
    if (stat == species.specialty()) gain += rule.specialtyBonus();
    int before = statValue(stat);
    int after = Math.min(rule.maxStat(), before + gain);
    switch (stat) {
      case STR -> str = after;
      case AGI -> agi = after;
      case MAG -> mag = after;
    }
    return new PetTraining(true, stat, after - before, growIfReady(rule));
  }

  /**
   * 전투 경험치 (M6-2에서 분배). 학생과 같은 표, 학생 레벨을 넘지 못하고 넘는 만큼은 쌓아 둔다. 레벨이 오르면 HP 가득.
   *
   * @return 오른 레벨 수
   */
  public int gainExp(int amount, int studentLevel, GrowthRule growth, PetRule rule) {
    if (amount < 0) throw new IllegalArgumentException("경험치는 음수일 수 없습니다");
    exp = (int) Math.min((long) exp + amount, MAX_STORED_EXP);
    int gained = 0;
    while (level < studentLevel && exp >= growth.expToNext(level)) {
      exp -= growth.expToNext(level);
      level++;
      gained++;
    }
    if (gained > 0) hp = battleStats(rule).maxHp();
    return gained;
  }

  /**
   * 끝난 전투를 펫에 반영한다 (docs/03 §2.5). 쓰러졌으면(hpLeft 0) HP 1로 깨어나고 보상 없음. 이긴 전투에 살아 있었으면 학생과 같은 경험치(학생
   * 레벨 상한)와 애정 +battleWinAffection.
   *
   * @param studentLevel 이번 전투 보상을 받은 뒤의 학생 레벨
   * @return 오른 레벨 수
   */
  public int endBattle(
      int hpLeft, boolean won, int exp, int studentLevel, GrowthRule growth, PetRule rule) {
    int maxHp = battleStats(rule).maxHp();
    hp = Math.clamp(hpLeft, 1, maxHp);
    if (!won || hpLeft <= 0) return 0;
    addAffection(rule.battleWinAffection(), rule);
    int levels = gainExp(exp, studentLevel, growth, rule);
    growIfReady(rule);
    return levels;
  }

  /** 전투 동행 여부 (편성 검증은 서비스가) */
  public void setInParty(boolean inParty) {
    this.inParty = inParty;
  }

  /** 지금 전투에 나설 수 있는지: 부화했고 배고픔이 minHunger 이상 (docs/03 §6.1) */
  public boolean canBattle(Instant now, PetRule rule) {
    return isHatched() && hungerAt(now, rule) >= rule.minHunger();
  }

  /** 전투 능력치 변환 (docs/03 §6.2). MP 대신 스킬 쿨타임을 쓴다 */
  public StatBlock battleStats(PetRule rule) {
    return new StatBlock(
        rule.hpBase() + level * rule.hpPerLevel() + str,
        0,
        rule.atkBase() + level + str / 2,
        rule.magBase() + level + mag / 2,
        rule.defBase() + level,
        rule.spdBase() + agi / 2);
  }

  public boolean isOwnedBy(Long studentId) {
    return this.studentId.equals(studentId);
  }

  private int statValue(PetStat stat) {
    return switch (stat) {
      case STR -> str;
      case AGI -> agi;
      case MAG -> mag;
    };
  }

  private void requireHatched() {
    if (!isHatched()) throw new BusinessException(ErrorCode.PET_NOT_HATCHED);
  }

  private void addAffection(int amount, PetRule rule) {
    affection = Math.min(rule.maxAffection(), affection + amount);
  }

  /** BABY → ADULT 조건을 채웠으면 성장. @return 이번에 자랐으면 true */
  private boolean growIfReady(PetRule rule) {
    if (stage != PetStage.BABY) return false;
    if (str + agi + mag < rule.adultStatSum() || affection < rule.adultAffection()) return false;
    stage = PetStage.ADULT;
    return true;
  }

  /** 경과한 감소를 저장 값에 반영한다. 감소 사이에 남은 시간은 이월, 0이 되면 기준 시각을 now로 */
  private void settleHunger(Instant now, PetRule rule) {
    int current = hungerAt(now, rule);
    if (current <= 0) {
      hunger = 0;
      hungerUpdatedAt = now;
      return;
    }
    long ticks = ticksSince(now, rule);
    hunger = current;
    hungerUpdatedAt = hungerUpdatedAt.plus(rule.hungerInterval().multipliedBy(ticks));
  }

  private long ticksSince(Instant now, PetRule rule) {
    Duration elapsed = Duration.between(hungerUpdatedAt, now);
    if (elapsed.isNegative()) return 0;
    return elapsed.toMillis() / rule.hungerInterval().toMillis();
  }
}
