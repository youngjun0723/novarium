package com.novarium.pet.service;

/**
 * "이 학생에게 진행 중인 전투가 있나"를 pet이 battle을 모른 채 묻는 통로 (의존성 역전). 패키지 의존은 battle → pet 한 방향(M6-2)이라 pet이
 * BattleRepository를 직접 쓰면 순환이 생긴다 — 그래서 인터페이스는 쓰는 쪽(pet)에 두고 구현은 battle 패키지가 한다.
 */
public interface OngoingBattles {

  boolean exists(Long studentId);
}
