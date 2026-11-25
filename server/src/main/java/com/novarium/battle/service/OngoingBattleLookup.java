package com.novarium.battle.service;

import com.novarium.battle.repository.BattleRepository;
import com.novarium.pet.service.OngoingBattles;
import org.springframework.stereotype.Component;

/** pet 패키지가 묻는 "진행 중 전투가 있나"의 구현 (battle → pet 의존 방향을 지킨다) */
@Component
class OngoingBattleLookup implements OngoingBattles {

  private final BattleRepository battles;

  OngoingBattleLookup(BattleRepository battles) {
    this.battles = battles;
  }

  @Override
  public boolean exists(Long studentId) {
    return battles.findByOngoingStudentId(studentId).isPresent();
  }
}
