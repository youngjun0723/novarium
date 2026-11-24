package com.novarium.battle.repository;

import com.novarium.battle.domain.Field;
import com.novarium.battle.domain.Monster;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonsterRepository extends JpaRepository<Monster, String> {

  /** 그 들판의 진급 시험 몬스터 (MVP는 들판마다 1마리, BattleDataSeedTest가 확인) */
  Optional<Monster> findByFieldAndExamTrue(Field field);
}
