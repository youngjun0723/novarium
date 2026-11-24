package com.novarium.pet.domain;

import com.novarium.student.domain.Element;

/** 펫 종 (docs/02 §4, MVP 2종). 원소 특기: 훈련 때 그 능력치는 +1 더 오른다 (docs/03 §6.3) */
public enum Species {
  /** 불씨여우 피코 — 힘 성장 빠름 */
  PIKO(Element.FIRE, PetStat.STR),
  /** 서리날개 모찌 — 민첩 성장 빠름 */
  MOCHI(Element.FROST, PetStat.AGI);

  private final Element element;
  private final PetStat specialty;

  Species(Element element, PetStat specialty) {
    this.element = element;
    this.specialty = specialty;
  }

  public Element element() {
    return element;
  }

  public PetStat specialty() {
    return specialty;
  }
}
