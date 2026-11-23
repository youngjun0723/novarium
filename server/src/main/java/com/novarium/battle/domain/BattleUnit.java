package com.novarium.battle.domain;

import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * 전투에 선 유닛 하나 (학생·펫·몬스터). 능력치는 전투 시작 시점 값으로 고정하고 HP·MP·게이지만 바뀐다.
 *
 * <p>바꾸는 메서드는 package-private이라 {@link BattleEngine}만 상태를 바꿀 수 있다.
 */
public final class BattleUnit {

  public enum Side {
    ALLY,
    ENEMY
  }

  public enum Kind {
    STUDENT,
    PET,
    MONSTER
  }

  /** 몬스터 드랍: 승리 시 chancePct% 확률로 itemCode 1개 */
  public record Drop(String itemCode, int chancePct) {
    public Drop {
      Objects.requireNonNull(itemCode);
      if (chancePct < 0 || chancePct > 100) throw new IllegalArgumentException("드랍 확률은 0~100");
    }
  }

  private int id = -1;
  private final Kind kind;
  private final String code;
  private final Element element;
  private final StatBlock stats;
  private final List<Spell> spells;
  private final int exp;
  private final int stardust;
  private final List<Drop> drops;

  private int hp;
  private int mp;
  private int gauge;
  private boolean guarding;

  /** 스킬 코드 → 남은 쿨타임 (정렬된 맵이라 직렬화 결과가 항상 같다) */
  private final Map<String, Integer> cooldowns = new TreeMap<>();

  private BattleUnit(
      Kind kind,
      String code,
      Element element,
      StatBlock stats,
      int hp,
      int mp,
      List<Spell> spells,
      int exp,
      int stardust,
      List<Drop> drops) {
    this.kind = Objects.requireNonNull(kind);
    this.code = Objects.requireNonNull(code);
    this.element = element;
    this.stats = Objects.requireNonNull(stats);
    this.spells = List.copyOf(spells);
    this.exp = exp;
    this.stardust = stardust;
    this.drops = List.copyOf(drops);
    this.hp = hp;
    this.mp = mp;
    if (stats.spd() < 1 || stats.maxHp() < 1 || stats.maxMp() < 0) {
      throw new IllegalArgumentException("spd·최대 HP는 1 이상이어야 합니다");
    }
    if (hp < 0 || hp > stats.maxHp() || mp < 0 || mp > stats.maxMp() || exp < 0 || stardust < 0) {
      throw new IllegalArgumentException("유닛 수치가 범위를 벗어났습니다");
    }
    if (spells.stream().map(Spell::code).distinct().count() != spells.size()) {
      throw new IllegalArgumentException("같은 마법이 두 번 들어 있습니다");
    }
  }

  /** 학생: 현재 HP·MP는 전투 밖에서 이어지는 값 */
  public static BattleUnit student(
      String name, Element element, StatBlock stats, int hp, int mp, List<Spell> spells) {
    return new BattleUnit(
        Kind.STUDENT,
        name,
        Objects.requireNonNull(element),
        stats,
        hp,
        mp,
        spells,
        0,
        0,
        List.of());
  }

  /** 펫: MP 대신 쿨타임을 쓴다 (docs/03 §6.4) */
  public static BattleUnit pet(
      String species, Element element, StatBlock stats, int hp, List<Spell> skills) {
    return new BattleUnit(
        Kind.PET, species, element, stats, hp, stats.maxMp(), skills, 0, 0, List.of());
  }

  /** 몬스터: HP·MP 가득 찬 채로 시작, 이기면 exp·stardust·drops */
  public static BattleUnit monster(
      String code,
      Element element,
      StatBlock stats,
      List<Spell> spells,
      int exp,
      int stardust,
      List<Drop> drops) {
    return new BattleUnit(
        Kind.MONSTER,
        code,
        element,
        stats,
        stats.maxHp(),
        stats.maxMp(),
        spells,
        exp,
        stardust,
        drops);
  }

  public int id() {
    return id;
  }

  public Kind kind() {
    return kind;
  }

  public Side side() {
    return kind == Kind.MONSTER ? Side.ENEMY : Side.ALLY;
  }

  /** 학생 이름 / 펫 종 / 몬스터 코드 */
  public String code() {
    return code;
  }

  /** 방어 원소. null이면 무속성 */
  public Element element() {
    return element;
  }

  public StatBlock stats() {
    return stats;
  }

  public List<Spell> spells() {
    return spells;
  }

  public int exp() {
    return exp;
  }

  public int stardust() {
    return stardust;
  }

  public List<Drop> drops() {
    return drops;
  }

  public int hp() {
    return hp;
  }

  public int mp() {
    return mp;
  }

  public int gauge() {
    return gauge;
  }

  /** 대기 중 (받는 피해 감소) */
  public boolean guarding() {
    return guarding;
  }

  public boolean isAlive() {
    return hp > 0;
  }

  public int cooldown(String spellCode) {
    return cooldowns.getOrDefault(spellCode, 0);
  }

  public Optional<Spell> spell(String spellCode) {
    return spells.stream().filter(s -> s.code().equals(spellCode)).findFirst();
  }

  BattleSnapshot.Unit snapshot() {
    return new BattleSnapshot.Unit(
        kind,
        code,
        element,
        stats,
        spells,
        exp,
        stardust,
        drops,
        hp,
        mp,
        gauge,
        guarding,
        new TreeMap<>(cooldowns));
  }

  /** 저장된 상태에서 되살린다 (쓰러진 유닛도 그대로). id는 BattleState가 매긴다 */
  static BattleUnit restore(BattleSnapshot.Unit u) {
    BattleUnit unit =
        new BattleUnit(
            u.kind(),
            u.code(),
            u.element(),
            u.stats(),
            u.hp(),
            u.mp(),
            u.spells(),
            u.exp(),
            u.stardust(),
            u.drops());
    unit.gauge = u.gauge();
    unit.guarding = u.guarding();
    if (u.cooldowns() != null) unit.cooldowns.putAll(u.cooldowns());
    return unit;
  }

  // --- BattleEngine 전용 ---

  void assignId(int id) {
    this.id = id;
  }

  void setGauge(int gauge) {
    this.gauge = gauge;
  }

  void addGauge(int amount) {
    this.gauge += amount;
  }

  void setGuarding(boolean guarding) {
    this.guarding = guarding;
  }

  /** 쓰러지면 게이지·대기도 지운다 */
  void takeDamage(int damage) {
    hp = Math.max(0, hp - damage);
    if (hp == 0) {
      gauge = 0;
      guarding = false;
    }
  }

  /**
   * @return 실제로 오른 양
   */
  int heal(int amount) {
    int healed = Math.min(amount, stats.maxHp() - hp);
    hp += healed;
    return healed;
  }

  /**
   * @return 실제로 오른 양
   */
  int restoreMp(int amount) {
    int restored = Math.min(amount, stats.maxMp() - mp);
    mp += restored;
    return restored;
  }

  void spend(Spell spell) {
    mp -= spell.mpCost();
    if (spell.cooldown() > 0) cooldowns.put(spell.code(), spell.cooldown());
  }

  /** 자기 차례가 시작될 때 */
  void tickCooldowns() {
    cooldowns.replaceAll((code, left) -> Math.max(0, left - 1));
    cooldowns.values().removeIf(left -> left == 0);
  }
}
