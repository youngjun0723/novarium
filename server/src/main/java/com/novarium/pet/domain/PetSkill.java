package com.novarium.pet.domain;

import java.util.Objects;

/**
 * 펫 스킬 (docs/03 §6.4). MP 대신 쿨타임을 쓰고, 마법 피해 공식의 위력으로 쓴다. 원소는 펫 종의 원소.
 *
 * @param code 클라이언트 연출 키 (FLAME_CLAW, FROST_FEATHER)
 */
public record PetSkill(String code, int power) {

  public PetSkill {
    Objects.requireNonNull(code, "code");
    if (power < 1) throw new IllegalArgumentException("스킬 위력은 1 이상");
  }
}
