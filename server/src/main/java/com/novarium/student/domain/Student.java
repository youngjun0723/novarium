package com.novarium.student.domain;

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
  @Version private long version;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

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

  public static Student create(
      Long accountId,
      String name,
      Element mainElement,
      Appearance appearance,
      int stardust,
      int energy,
      Instant now) {
    return new Student(accountId, name, mainElement, appearance, stardust, energy, now);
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

  private long ticksSince(Instant now, EnergyRule rule) {
    Duration elapsed = Duration.between(energyUpdatedAt, now);
    if (elapsed.isNegative()) {
      return 0;
    }
    return elapsed.toMillis() / rule.regenInterval().toMillis();
  }
}
