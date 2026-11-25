package com.novarium.item.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** 아이템 정의 (docs/03 §7.1, V9 Flyway 시드). 읽기 전용 기준 데이터 */
@Entity
@Immutable // 기준 데이터: 바꾸려면 Flyway 마이그레이션
@Table(name = "item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {

  @Id private String code;

  @Column(nullable = false)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private ItemType type;

  /** 별가루 */
  @Column(nullable = false)
  private int price;

  /** 소모품: 회복량 */
  @Column(name = "heal_hp", nullable = false)
  private int healHp;

  @Column(name = "heal_mp", nullable = false)
  private int healMp;

  /** 지팡이: 마력 보너스 (장착은 M7-2) */
  @Column(name = "mag_bonus", nullable = false)
  private int magBonus;

  /** 지팡이 장착 조건 (M7-2). 사는 것은 조건 없이 */
  @Column(name = "req_level", nullable = false)
  private int reqLevel;

  @Column(name = "req_year", nullable = false)
  private int reqYear;

  /** 가구 크기 (칸, 회전 0도 기준). 가구가 아니면 1×1 (V13) */
  @Column(nullable = false)
  private int width;

  @Column(nullable = false)
  private int height;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private ItemTheme theme;
}
