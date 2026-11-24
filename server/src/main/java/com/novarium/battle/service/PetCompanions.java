package com.novarium.battle.service;

import com.novarium.battle.domain.BattleState;
import com.novarium.battle.domain.BattleUnit;
import com.novarium.battle.domain.Spell;
import com.novarium.pet.config.PetBalance;
import com.novarium.pet.domain.Pet;
import com.novarium.pet.domain.PetRule;
import com.novarium.pet.domain.PetSkill;
import com.novarium.pet.domain.Species;
import com.novarium.pet.repository.PetRepository;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.StatBlock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 전투 동행 펫 (docs/03 §2.1, §6). 파티 펫 → 전투 유닛, 끝난 전투 → 펫 HP·경험치·애정.
 *
 * <p>전투 유닛의 code는 펫 종(PIKO·MOCHI)이다. 학생은 종마다 1마리만 가지므로(UNIQUE) 종으로 펫을 다시 찾는다.
 */
@Component
public class PetCompanions {

  private final PetRepository petRepository;
  private final PetRule rule;
  private final GrowthRule growthRule;

  public PetCompanions(
      PetRepository petRepository, PetBalance petBalance, GrowthBalance growthBalance) {
    this.petRepository = petRepository;
    this.rule = petBalance.pet();
    this.growthRule = growthBalance.rule();
  }

  /** 이번 전투에 나설 펫: 파티에 있고, 부화했고, 배고픔이 minHunger 이상 (배고픈 펫은 이번 전투만 빠진다) */
  @Transactional(propagation = Propagation.MANDATORY)
  public List<BattleUnit> party(Long studentId, Instant now) {
    return petRepository.findByStudentIdOrderById(studentId).stream()
        .filter(Pet::isInParty)
        .filter(p -> p.canBattle(now, rule))
        .limit(rule.maxParty())
        .map(this::unit)
        .toList();
  }

  /**
   * 끝난 전투를 동행 펫에 반영한다. 학생 보상과 같은 트랜잭션.
   *
   * @param studentLevel 이번 보상을 받은 뒤의 학생 레벨 (펫은 이를 넘지 못한다)
   * @return 펫 종 → 오른 레벨 수 (동행 펫이 없으면 빈 맵)
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public Map<String, Integer> applyResult(Long studentId, BattleState state, int studentLevel) {
    List<BattleUnit> petUnits =
        state.units().stream().filter(u -> u.kind() == BattleUnit.Kind.PET).toList();
    if (petUnits.isEmpty()) return Map.of();
    Map<String, Pet> pets =
        petRepository.findByStudentIdOrderById(studentId).stream()
            .collect(Collectors.toMap(p -> p.getSpecies().name(), Function.identity()));
    boolean won = state.status() == BattleState.Status.WON;
    int exp = won ? state.rewards().exp() : 0;
    Map<String, Integer> levels = new LinkedHashMap<>();
    for (BattleUnit unit : petUnits) {
      Pet pet = pets.get(unit.code());
      if (pet == null) continue; // 펫은 지울 수 없어 실제로는 없지만, 없으면 반영할 대상도 없다
      levels.put(unit.code(), pet.endBattle(unit.hp(), won, exp, studentLevel, growthRule, rule));
    }
    return levels;
  }

  private BattleUnit unit(Pet pet) {
    Species species = pet.getSpecies();
    StatBlock stats = pet.battleStats(rule);
    PetSkill skill = rule.skills().get(species);
    Spell spell =
        new Spell(
            skill.code(),
            species.element(),
            Spell.Target.SINGLE,
            rule.skillPower(species, pet.getStage()),
            0,
            rule.skillCooldown());
    return BattleUnit.pet(
        species.name(),
        species.element(),
        stats,
        // 쓰러진 채(0) 나설 수 없고, 밸런스 조정으로 최대치가 줄었으면 최대치로
        Math.clamp(pet.getHp(), 1, stats.maxHp()),
        List.of(spell));
  }
}
