package com.novarium.magic.service;

import com.novarium.battle.domain.Spell;
import com.novarium.battle.domain.SpellDefinition;
import com.novarium.battle.repository.SpellDefinitionRepository;
import com.novarium.magic.domain.SpellProgress;
import com.novarium.magic.repository.SpellProgressRepository;
import com.novarium.student.domain.Student;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/** 학생이 익힌 마법 (수업·전투가 함께 쓴다). spell_progress의 습득 + 주 원소 1단계(입학 때 이미 앎, docs/03 §4.2). */
@Component
public class SpellBook {

  private final SpellDefinitionRepository spellRepository;
  private final SpellProgressRepository progressRepository;

  public SpellBook(
      SpellDefinitionRepository spellRepository, SpellProgressRepository progressRepository) {
    this.spellRepository = spellRepository;
    this.progressRepository = progressRepository;
  }

  /** 주 원소 1단계 마법은 수업 없이 입학 때 안다 */
  public static boolean knownFromStart(SpellDefinition spell, Student student) {
    return spell.getTier() == 1 && spell.getElement() == student.getMainElement();
  }

  /** 이미 읽어 둔 마법 표·진행도로 계산 (같은 요청에서 두 번 읽지 않게) */
  public static Set<String> learnedCodes(
      Student student, Collection<SpellDefinition> spells, Collection<SpellProgress> progress) {
    Set<String> learned = new TreeSet<>();
    for (SpellProgress p : progress) {
      if (p.isLearned()) learned.add(p.getSpellCode());
    }
    for (SpellDefinition spell : spells) {
      if (knownFromStart(spell, student)) learned.add(spell.getCode());
    }
    return learned;
  }

  public Set<String> learnedCodes(Student student) {
    return learnedCodes(
        student, spellRepository.findAll(), progressRepository.findByStudentId(student.getId()));
  }

  /** 익힌 마법 정의 (코드 순). 미션 수락 때 "이미 배운 것" 확인용 */
  public List<SpellDefinition> learnedDefinitions(Student student) {
    List<SpellDefinition> spells = spellRepository.findAll(Sort.by("code"));
    Set<String> learned =
        learnedCodes(student, spells, progressRepository.findByStudentId(student.getId()));
    return spells.stream().filter(spell -> learned.contains(spell.getCode())).toList();
  }

  /** 전투에서 쓸 수 있는 마법 (코드 순) */
  public List<Spell> battleSpells(Student student) {
    return learnedDefinitions(student).stream().map(SpellDefinition::toSpell).toList();
  }
}
