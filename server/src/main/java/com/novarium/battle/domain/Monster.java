package com.novarium.battle.domain;

import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** 몬스터 정의 (docs/03 §3.2, Flyway 시드). 읽기 전용 기준 데이터 */
@Entity
@Immutable // 기준 데이터: 실수로 바꿔도 DB에 쓰지 않는다 (바꾸려면 Flyway 마이그레이션)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Monster {

  @Id private String code;

  @Column(nullable = false)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Field field;

  /** null이면 무속성 */
  @Enumerated(EnumType.STRING)
  private Element element;

  @Column(nullable = false)
  private int level;

  @Column(nullable = false)
  private int hp;

  @Column(nullable = false)
  private int atk;

  @Column(nullable = false)
  private int mag;

  @Column(nullable = false)
  private int def;

  @Column(nullable = false)
  private int spd;

  @Column(nullable = false)
  private int exp;

  @Column(nullable = false)
  private int stardust;

  /** 진급 시험 전용 (조우표에 없음) */
  @Column(nullable = false)
  private boolean exam;

  /** 쓰는 마법 1개. 없으면 때리기만 */
  @Column(name = "spell_code")
  private String spellCode;

  /** 몇 줄 안 되고 전투 유닛을 만들 때 항상 필요해서 함께 읽는다. 순서 고정(드랍 판정 순서 = 재현성) */
  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "monster_drop", joinColumns = @JoinColumn(name = "monster_code"))
  @OrderBy("itemCode")
  private List<MonsterDrop> drops = new ArrayList<>();

  /** 읽기 전용 보기 (기준 데이터를 서비스에서 바꾸지 못하게) */
  public List<MonsterDrop> getDrops() {
    return Collections.unmodifiableList(drops);
  }

  /** 몬스터는 MP가 없다 */
  public StatBlock stats() {
    return new StatBlock(hp, 0, atk, mag, def, spd);
  }

  /**
   * 전투 유닛으로. 마법 정의는 서비스가 spellCode로 찾아 넘긴다.
   *
   * @param spell spellCode가 있으면 그 마법, 없으면 null
   */
  public BattleUnit toBattleUnit(SpellDefinition spell) {
    String given = spell == null ? null : spell.getCode();
    if (!Objects.equals(spellCode, given)) {
      throw new IllegalArgumentException(code + "의 마법은 " + spellCode + "인데 " + given + "을 받았습니다");
    }
    return BattleUnit.monster(
        code,
        element,
        stats(),
        spell == null ? List.of() : List.of(spell.toMonsterSpell()),
        exp,
        stardust,
        drops.stream().map(MonsterDrop::toDrop).toList());
  }
}
