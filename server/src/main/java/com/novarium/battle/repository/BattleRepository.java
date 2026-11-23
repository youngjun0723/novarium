package com.novarium.battle.repository;

import com.novarium.battle.domain.Battle;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BattleRepository extends JpaRepository<Battle, Long> {

  /** 학생의 진행 중 전투 (UNIQUE라 최대 1개) */
  Optional<Battle> findByOngoingStudentId(Long studentId);
}
