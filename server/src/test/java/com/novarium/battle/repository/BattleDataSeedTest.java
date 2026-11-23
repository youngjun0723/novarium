package com.novarium.battle.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import com.novarium.battle.domain.BattleUnit;
import com.novarium.battle.domain.Encounter;
import com.novarium.battle.domain.EncounterTable;
import com.novarium.battle.domain.Field;
import com.novarium.battle.domain.Monster;
import com.novarium.battle.domain.MonsterDrop;
import com.novarium.battle.domain.Spell;
import com.novarium.battle.domain.SpellDefinition;
import com.novarium.common.random.SeededRandom;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Flyway 시드(V4)가 docs/03-시스템설계.md §3·§4 표와 같은지 확인한다. 문서를 고치면 이 표도 같이 고친다. */
@SpringBootTest
class BattleDataSeedTest {

  @Autowired SpellDefinitionRepository spells;
  @Autowired MonsterRepository monsters;
  @Autowired EncounterRepository encounters;
  @Autowired JdbcTemplate jdbc;

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      nullValues = "-",
      value = {
        "FIRE_1,  불씨 튕기기, FIRE,  1, SINGLE, 12,  3, 1, 1, -",
        "FIRE_2,  화염구,     FIRE,  2, SINGLE, 28,  7, 1, 5, FIRE_1",
        "FIRE_3,  불꽃 회오리, FIRE,  3, ALL,    22, 12, 2, 1, FIRE_2",
        "FROST_1, 서리 숨결,   FROST, 1, SINGLE, 11,  3, 1, 1, -",
        "FROST_2, 얼음 창,     FROST, 2, SINGLE, 27,  7, 1, 5, FROST_1",
        "FROST_3, 서리 폭발,   FROST, 3, ALL,    21, 12, 2, 1, FROST_2"
      })
  void 마법_6종(
      String code,
      String name,
      Element element,
      int tier,
      Spell.Target target,
      int power,
      int mp,
      int year,
      int level,
      String requires) {
    SpellDefinition s = spells.findById(code).orElseThrow();

    assertThat(s.getName()).isEqualTo(name);
    assertThat(s.getElement()).isEqualTo(element);
    assertThat(s.getTier()).isEqualTo(tier);
    assertThat(s.getTarget()).isEqualTo(target);
    assertThat(s.getPower()).isEqualTo(power);
    assertThat(s.getMpCost()).isEqualTo(mp);
    assertThat(s.getReqYear()).isEqualTo(year);
    assertThat(s.getReqLevel()).isEqualTo(level);
    assertThat(s.getReqSpellCode()).isEqualTo(requires);
    assertThat(spells.count()).isEqualTo(6);
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      nullValues = "-",
      value = {
        "EMBER_NEWT,   불씨 도롱뇽, ASHWIND_PLAINS,  FIRE,   2,  30,  7,  4,  3,  8,   6,   4, false, -",
        "ASH_BAT,      재먼지 박쥐, ASHWIND_PLAINS,  FIRE,   4,  26,  9,  6,  3, 16,   9,   5, false, FIRE_1",
        "LAVA_SNAIL,   용암 달팽이, ASHWIND_PLAINS,  FIRE,   6,  70, 10,  8, 12,  5,  16,   8, false, FIRE_1",
        "CINDER_GOLEM, 숯불 골렘,   ASHWIND_PLAINS,  FIRE,  10, 320, 18, 16, 14,  9, 120, 100, true,  FIRE_2",
        "SNOW_HARE,    눈뭉치 토끼, FROSTMIST_SHORE, FROST,  2,  28,  6,  5,  3, 12,   6,   4, false, -",
        "ICICLE_BAT,   고드름 박쥐, FROSTMIST_SHORE, FROST,  4,  24,  8,  8,  3, 15,   9,   5, false, FROST_1",
        "FROST_WOLF,   서리 늑대,   FROSTMIST_SHORE, FROST,  6,  60, 13,  4,  8, 12,  16,   8, false, -",
        "GLACIER_BEAR, 빙하 곰,     FROSTMIST_SHORE, FROST, 10, 340, 20, 12, 16,  8, 120, 100, true,  FROST_2"
      })
  void 몬스터_8종(
      String code,
      String name,
      Field field,
      Element element,
      int level,
      int hp,
      int atk,
      int mag,
      int def,
      int spd,
      int exp,
      int stardust,
      boolean exam,
      String spellCode) {
    Monster m = monsters.findById(code).orElseThrow();

    assertThat(m.getName()).isEqualTo(name);
    assertThat(m.getField()).isEqualTo(field);
    assertThat(m.getElement()).isEqualTo(element);
    assertThat(m.getLevel()).isEqualTo(level);
    assertThat(m.stats()).isEqualTo(new StatBlock(hp, 0, atk, mag, def, spd));
    assertThat(m.getExp()).isEqualTo(exp);
    assertThat(m.getStardust()).isEqualTo(stardust);
    assertThat(m.isExam()).isEqualTo(exam);
    assertThat(m.getSpellCode()).isEqualTo(spellCode);
    assertThat(monsters.count()).isEqualTo(8);
  }

  @Test
  void 드랍표() {
    assertThat(monsters.findById("EMBER_NEWT").orElseThrow().getDrops())
        .containsExactly(new MonsterDrop("HP_POTION", 10));
    assertThat(monsters.findById("LAVA_SNAIL").orElseThrow().getDrops())
        .containsExactly(new MonsterDrop("MP_POTION", 10));
    assertThat(monsters.findById("SNOW_HARE").orElseThrow().getDrops())
        .containsExactly(new MonsterDrop("HP_POTION", 10));
    assertThat(monsters.findById("FROST_WOLF").orElseThrow().getDrops())
        .containsExactly(new MonsterDrop("MP_POTION", 10));
    assertThat(monsters.findById("ASH_BAT").orElseThrow().getDrops()).isEmpty();
  }

  @Test
  void 조우표는_들판별로_약한_몬스터_위주이고_순서가_고정이다() {
    // 같은 시드 → 같은 몬스터가 되려면 조회 순서도 항상 같아야 한다 (ORDER BY)
    assertThat(encounters.findByFieldOrderByMonsterCode(Field.ASHWIND_PLAINS))
        .extracting(
            Encounter::getMonsterCode,
            Encounter::getWeight,
            Encounter::getMinCount,
            Encounter::getMaxCount)
        .containsExactly(
            tuple("ASH_BAT", 35, 1, 2),
            tuple("EMBER_NEWT", 50, 1, 3),
            tuple("LAVA_SNAIL", 15, 1, 1));
    assertThat(encounters.findByFieldOrderByMonsterCode(Field.FROSTMIST_SHORE))
        .extracting(
            Encounter::getMonsterCode,
            Encounter::getWeight,
            Encounter::getMinCount,
            Encounter::getMaxCount)
        .containsExactly(
            tuple("FROST_WOLF", 15, 1, 1),
            tuple("ICICLE_BAT", 35, 1, 2),
            tuple("SNOW_HARE", 50, 1, 3));
  }

  @Test
  void 조우표의_몬스터는_그_들판_소속이고_시험_몬스터는_없다() {
    for (Field field : Field.values()) {
      for (Encounter e : encounters.findByFieldOrderByMonsterCode(field)) {
        Monster m = monsters.findById(e.getMonsterCode()).orElseThrow();
        assertThat(m.getField()).isEqualTo(field);
        assertThat(m.isExam()).as(m.getCode()).isFalse();
      }
    }
  }

  @Test
  void 조우표로_뽑은_몬스터를_전투_유닛으로_바꿀_수_있다() {
    EncounterTable table =
        EncounterTable.of(
            encounters.findByFieldOrderByMonsterCode(Field.FROSTMIST_SHORE).stream()
                .map(Encounter::toEntry)
                .toList());

    List<String> codes = table.roll(new SeededRandom(42));

    assertThat(codes).isNotEmpty().hasSizeLessThanOrEqualTo(3);
    for (String code : codes) {
      Monster m = monsters.findById(code).orElseThrow();
      SpellDefinition spell =
          m.getSpellCode() == null ? null : spells.findById(m.getSpellCode()).orElseThrow();
      BattleUnit unit = m.toBattleUnit(spell);
      assertThat(unit.hp()).isEqualTo(m.getHp());
      assertThat(unit.element()).isEqualTo(Element.FROST);
    }
  }

  @Test
  void 몬스터_마법은_MP를_쓰지_않는다() {
    Monster bear = monsters.findById("GLACIER_BEAR").orElseThrow();

    BattleUnit unit = bear.toBattleUnit(spells.findById("FROST_2").orElseThrow());

    assertThat(unit.spells())
        .containsExactly(new Spell("FROST_2", Element.FROST, Spell.Target.SINGLE, 27, 0, 0));
    assertThat(unit.exp()).isEqualTo(120);
    assertThat(unit.stardust()).isEqualTo(100);
  }

  @Test
  void 몬스터와_다른_마법을_넘기면_거부() {
    Monster bat = monsters.findById("ASH_BAT").orElseThrow();

    assertThatThrownBy(() -> bat.toBattleUnit(spells.findById("FROST_1").orElseThrow()))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> bat.toBattleUnit(null)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 학생용_마법은_MP와_위력을_그대로_쓴다() {
    assertThat(spells.findById("FIRE_3").orElseThrow().toSpell())
        .isEqualTo(new Spell("FIRE_3", Element.FIRE, Spell.Target.ALL, 22, 12, 0));
  }

  @Test
  @Transactional // 제약이 풀려 INSERT가 성공해도 롤백돼 다른 테스트를 오염시키지 않게
  void DB_제약이_잘못된_조우표를_막는다() {
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO encounter (field, monster_code, weight, min_count, max_count)"
                    + " VALUES ('ASHWIND_PLAINS', 'SNOW_HARE', 10, 1, 1)"))
        .as("다른 들판의 몬스터 (복합 FK)")
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO encounter (field, monster_code, weight, min_count, max_count)"
                    + " VALUES ('FROSTMIST_SHORE', 'GLACIER_BEAR', 10, 1, 1)"))
        .as("시험 몬스터 (복합 FK의 exam = FALSE)")
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO encounter (field, monster_code, weight, min_count, max_count)"
                    + " VALUES ('ASHWIND_PLAINS', 'CINDER_GOLEM', 10, 1, 4)"))
        .as("적은 최대 3마리 (CHECK)")
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO encounter (field, monster_code, weight, min_count, max_count)"
                    + " VALUES ('ASHWIND_PLAINS', 'NO_SUCH', 10, 1, 1)"))
        .as("없는 몬스터 (FK)")
        .isInstanceOf(DataIntegrityViolationException.class);
  }
}
