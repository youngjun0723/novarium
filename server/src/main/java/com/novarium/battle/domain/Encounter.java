package com.novarium.battle.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** 조우표 한 줄 (docs/03 §3.1). PK = (들판, 몬스터) */
@Entity
@Immutable // 기준 데이터: 실수로 바꿔도 DB에 쓰지 않는다 (바꾸려면 Flyway 마이그레이션)
@IdClass(Encounter.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Encounter {

  @Id
  @Enumerated(EnumType.STRING)
  private Field field;

  @Id
  @Column(name = "monster_code")
  private String monsterCode;

  @Column(nullable = false)
  private int weight;

  @Column(name = "min_count", nullable = false)
  private int minCount;

  @Column(name = "max_count", nullable = false)
  private int maxCount;

  public EncounterTable.Entry toEntry() {
    return new EncounterTable.Entry(monsterCode, weight, minCount, maxCount);
  }

  /** 복합 키 */
  @NoArgsConstructor
  @EqualsAndHashCode
  public static class Key implements Serializable {
    private Field field;
    private String monsterCode;
  }
}
