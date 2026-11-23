package com.novarium.battle.domain;

import com.novarium.student.domain.Element;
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

/**
 * 마법 정의 (docs/03 §4.1, Flyway 시드). 읽기 전용 기준 데이터. 전투 엔진에는 {@link Spell} 값으로 바꿔 넘긴다.
 *
 * <p>배울 조건(학년·레벨·선행 마법)은 M5-1 수업에서 쓴다.
 */
@Entity
@Immutable // 기준 데이터: 실수로 바꿔도 DB에 쓰지 않는다 (바꾸려면 Flyway 마이그레이션)
@Table(name = "spell")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SpellDefinition {

  @Id private String code;

  @Column(nullable = false)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Element element;

  @Column(nullable = false)
  private int tier;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Spell.Target target;

  @Column(nullable = false)
  private int power;

  @Column(name = "mp_cost", nullable = false)
  private int mpCost;

  @Column(name = "req_year", nullable = false)
  private int reqYear;

  @Column(name = "req_level", nullable = false)
  private int reqLevel;

  @Column(name = "req_spell_code")
  private String reqSpellCode;

  /** 배울 조건 (M5-1 수업) */
  public com.novarium.magic.domain.SpellEligibility.Requirement requirement() {
    return new com.novarium.magic.domain.SpellEligibility.Requirement(
        code, reqYear, reqLevel, reqSpellCode);
  }

  /** 학생이 쓰는 마법 */
  public Spell toSpell() {
    return new Spell(code, element, target, power, mpCost, 0);
  }

  /** 몬스터가 쓰는 마법: 몬스터는 MP가 없어 소모 0 (판정 확률로만 쓴다, docs/03 §3.2) */
  public Spell toMonsterSpell() {
    return new Spell(code, element, target, power, 0, 0);
  }
}
