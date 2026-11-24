package com.novarium.student.domain;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학생(플레이어). 계정당 한 명.
 *
 * <p>기력은 매번 DB에 쓰지 않는다. 마지막으로 저장한 값(energy)과 그 시각(energyUpdatedAt)만 두고, 지금 기력은 경과 시간으로 계산한다. 스케줄러가
 * 필요 없고, 시각만 고정하면 테스트가 쉽다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Student {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false, unique = true)
  private Long accountId;

  @Column(nullable = false, length = 12)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(name = "main_element", nullable = false, length = 10)
  private Element mainElement;

  @Embedded private Appearance appearance;

  @Column(nullable = false)
  private int stardust;

  @Column(nullable = false)
  private int energy;

  @Column(name = "energy_updated_at", nullable = false)
  private Instant energyUpdatedAt;

  /** 낙관적 락: 별가루·기력을 동시에 바꾸는 요청이 서로 덮어쓰지 않게 */
  /** 저장하는 경험치 상한 (오버플로 방지). 진급으로 Lv15까지 올리기에 충분히 크다 */
  static final int MAX_STORED_EXP = 9_999_999;

  /** V3 ck_student_credits와 같은 값 */
  public static final int MAX_CREDITS = 999;

  @Version private long version;

  // ---- 성장 (docs/03-시스템설계.md §1, §5). 능력치는 GrowthRule로 계산하고 저장하지 않는다 ----
  @Column(nullable = false)
  private int level = 1;

  @Column(nullable = false)
  private int exp;

  @Column(name = "school_year", nullable = false)
  private int year = 1;

  @Column(nullable = false)
  private int credits;

  @Column(nullable = false)
  private int hp;

  @Column(nullable = false)
  private int mp;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  /** 장착한 지팡이 (M7-2). 조건 확인은 EquipmentService가 아이템 데이터로 한다 */
  @Column(name = "staff_item_code")
  private String staffItemCode;

  /** 쉼터: restDate(04시 기준 하루)에 쉰 횟수 (M7-3a) */
  @Column(name = "rest_count", nullable = false)
  private int restCount;

  @Column(name = "rest_date")
  private LocalDate restDate;

  private Student(
      Long accountId,
      String name,
      Element mainElement,
      Appearance appearance,
      int stardust,
      int energy,
      Instant now) {
    this.accountId = accountId;
    this.name = name;
    this.mainElement = mainElement;
    this.appearance = appearance;
    this.stardust = stardust;
    this.energy = energy;
    this.energyUpdatedAt = now;
    this.createdAt = now;
  }

  /** 새 학생. 성장 값(Lv1, 1학년, 학점, HP·MP 가득)까지 채운 완전한 상태로만 만든다 (빠뜨린 채 저장되지 않게). */
  public static Student create(
      Long accountId,
      String name,
      Element mainElement,
      Appearance appearance,
      int stardust,
      int energy,
      Instant now,
      GrowthRule rule,
      int initialCredits) {
    Student student = new Student(accountId, name, mainElement, appearance, stardust, energy, now);
    student.initGrowth(rule, initialCredits);
    return student;
  }

  /** now 시점의 기력 (저장 값 + 경과한 회복 틱, 최대치까지). 상태를 바꾸지 않는다. */
  public int energyAt(Instant now, EnergyRule rule) {
    if (energy >= rule.max()) {
      return rule.max();
    }
    return (int) Math.min(rule.max(), energy + ticksSince(now, rule));
  }

  /** 다음 1이 회복되는 시각. 가득 찼으면 null */
  public Instant nextEnergyAt(Instant now, EnergyRule rule) {
    if (energyAt(now, rule) >= rule.max()) {
      return null;
    }
    Instant next =
        energyUpdatedAt.plus(rule.regenInterval().multipliedBy(ticksSince(now, rule) + 1));
    // 서버 시계가 뒤로 가 기준 시각이 미래에 있어도, 다음 회복은 지금부터 한 간격을 넘지 않게
    Instant latest = now.plus(rule.regenInterval());
    return next.isAfter(latest) ? latest : next;
  }

  /**
   * 경과 시간만큼의 회복을 저장 값에 반영한다. 기력을 쓰기 직전에 부른다. 다음 틱까지 남은 시간은 버리지 않고 이월하고, 가득 찼으면 기준 시각을 now로 옮겨 가득 찬
   * 동안의 시간이 쌓이지 않게 한다.
   */
  public void regenerateEnergy(Instant now, EnergyRule rule) {
    int current = energyAt(now, rule);
    if (current >= rule.max()) {
      this.energy = rule.max();
      this.energyUpdatedAt = now;
      return;
    }
    long ticks = ticksSince(now, rule);
    this.energy = current;
    this.energyUpdatedAt = energyUpdatedAt.plus(rule.regenInterval().multipliedBy(ticks));
  }

  /** 새 학생: Lv1, 1학년, HP·MP 가득 */
  private void initGrowth(GrowthRule rule, int initialCredits) {
    this.level = 1;
    this.exp = 0;
    this.year = 1;
    this.credits = initialCredits;
    StatBlock stats = stats(rule);
    this.hp = stats.maxHp();
    this.mp = stats.maxMp();
  }

  /** 맨손 능력치. HP·MP 최대치 계산용 (지팡이는 마력만 더하므로 최대치에 영향 없음) */
  public StatBlock stats(GrowthRule rule) {
    return rule.stats(level, mainElement, 0);
  }

  /** 장착한 지팡이의 마력까지 더한 능력치 (화면·전투용) */
  public StatBlock stats(GrowthRule rule, int staffMag) {
    return rule.stats(level, mainElement, staffMag);
  }

  public void equipStaff(String itemCode) {
    this.staffItemCode = Objects.requireNonNull(itemCode);
  }

  public void unequipStaff() {
    this.staffItemCode = null;
  }

  public int restsLeft(LocalDate today, int dailyLimit) {
    int used = today.equals(restDate) ? restCount : 0;
    return Math.max(0, dailyLimit - used);
  }

  /**
   * 쉼터 휴식 (docs/03 §10): 기력 energyCost로 HP·MP를 가득. 확인 순서: 오늘 횟수 → 회복할 게 있는가(가득이면 기력 보호) → 기력. 거절되면
   * 아무것도 바꾸지 않는다.
   *
   * @param today 04시 기준 '오늘' (하루 계산은 부르는 쪽이 — student가 쉼터 설정을 모르게)
   */
  public void rest(
      LocalDate today,
      int dailyLimit,
      int energyCost,
      Instant now,
      EnergyRule energyRule,
      GrowthRule growthRule) {
    if (restsLeft(today, dailyLimit) <= 0) throw new BusinessException(ErrorCode.REST_DAILY_LIMIT);
    StatBlock max = stats(growthRule);
    if (hp >= max.maxHp() && mp >= max.maxMp()) {
      throw new BusinessException(ErrorCode.REST_NOT_NEEDED);
    }
    spendEnergy(energyCost, now, energyRule);
    this.hp = max.maxHp();
    this.mp = max.maxMp();
    this.restCount = today.equals(restDate) ? restCount + 1 : 1;
    this.restDate = today;
  }

  /**
   * 경험치를 얻는다. 필요량을 넘으면 여러 레벨이 한 번에 오르고 남은 양은 이월된다. 학년 상한에 닿으면 레벨은 멈추고 경험치만 쌓인다. 레벨이 하나라도 오르면 HP·MP를
   * 새 최대치로 채운다.
   *
   * @return 오른 레벨 수
   */
  public int gainExp(int amount, GrowthRule rule) {
    if (amount < 0) throw new IllegalArgumentException("경험치는 음수일 수 없습니다");
    // 상한에 걸린 동안에도 쌓이므로 int 범위를 넘지 않게 자른다
    this.exp = (int) Math.min((long) exp + amount, MAX_STORED_EXP);
    int gained = 0;
    int cap = rule.levelCapFor(year);
    while (level < cap && exp >= rule.expToNext(level)) {
      exp -= rule.expToNext(level);
      level++;
      gained++;
    }
    if (gained > 0) {
      StatBlock stats = stats(rule);
      this.hp = stats.maxHp();
      this.mp = stats.maxMp();
    }
    return gained;
  }

  /** 진급 (진급 시험 통과, M5-4). 상한이 풀리므로 쌓여 있던 경험치로 바로 레벨이 오를 수 있다 */
  public void promote(GrowthRule rule) {
    this.year = 2;
    gainExp(0, rule);
  }

  /** 전투가 끝난 뒤 남은 HP·MP를 저장한다 (0~최대치로 자름) */
  public void setHpMp(int hp, int mp, GrowthRule rule) {
    StatBlock stats = stats(rule);
    this.hp = Math.clamp(hp, 0, stats.maxHp());
    this.mp = Math.clamp(mp, 0, stats.maxMp());
  }

  /** 기력을 쓴다 (수업·훈련 등). 지금까지의 회복분을 먼저 반영하고, 모자라면 아무것도 바꾸지 않고 거부한다 */
  public void spendEnergy(int amount, Instant now, EnergyRule rule) {
    if (amount < 0) throw new IllegalArgumentException("음수는 쓸 수 없습니다");
    if (energyAt(now, rule) < amount) throw new BusinessException(ErrorCode.NOT_ENOUGH_ENERGY);
    regenerateEnergy(now, rule);
    this.energy -= amount;
  }

  /** 학점을 쓴다 (마법 수업). 모자라면 거부 */
  public void spendCredits(int amount) {
    if (amount < 0) throw new IllegalArgumentException("음수는 쓸 수 없습니다");
    if (credits < amount) throw new BusinessException(ErrorCode.NOT_ENOUGH_CREDITS);
    this.credits -= amount;
  }

  /** 학점을 얻는다 (미션 보상). V3 ck_student_credits 상한에서 자른다 */
  public void gainCredits(int amount) {
    if (amount < 0) throw new IllegalArgumentException("학점 보상은 음수일 수 없습니다");
    this.credits = (int) Math.min((long) credits + amount, MAX_CREDITS);
  }

  /** 별가루를 얻는다. 상한(DB CHECK와 같은 값)에서 자른다 */
  public void gainStardust(int amount, int max) {
    if (amount < 0) throw new IllegalArgumentException("별가루 보상은 음수일 수 없습니다");
    this.stardust = (int) Math.min((long) stardust + amount, max);
  }

  /** HP·MP를 더하거나 뺀다 (0~최대치로 자름) */
  public void changeHpMp(int deltaHp, int deltaMp, GrowthRule rule) {
    StatBlock stats = stats(rule);
    this.hp = Math.clamp((long) hp + deltaHp, 0, stats.maxHp());
    this.mp = Math.clamp((long) mp + deltaMp, 0, stats.maxMp());
  }

  private long ticksSince(Instant now, EnergyRule rule) {
    Duration elapsed = Duration.between(energyUpdatedAt, now);
    if (elapsed.isNegative()) {
      return 0;
    }
    return elapsed.toMillis() / rule.regenInterval().toMillis();
  }
}
