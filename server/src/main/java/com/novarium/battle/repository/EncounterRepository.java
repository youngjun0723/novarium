package com.novarium.battle.repository;

import com.novarium.battle.domain.Encounter;
import com.novarium.battle.domain.Field;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EncounterRepository extends JpaRepository<Encounter, Encounter.Key> {

  /** 순서를 고정해야 같은 난수 → 같은 조우 (EncounterTable은 목록 순서로 구간을 나눈다) */
  List<Encounter> findByFieldOrderByMonsterCode(Field field);
}
