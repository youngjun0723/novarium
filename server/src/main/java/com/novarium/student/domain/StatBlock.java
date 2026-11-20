package com.novarium.student.domain;

/** 전투 능력치 묶음 (docs/03-시스템설계.md §1.2). 기본값·레벨당 성장·원소 보너스도 같은 모양으로 쓴다. */
public record StatBlock(int maxHp, int maxMp, int atk, int mag, int def, int spd) {

  public static final StatBlock ZERO = new StatBlock(0, 0, 0, 0, 0, 0);

  public StatBlock plus(StatBlock o) {
    return new StatBlock(
        maxHp + o.maxHp, maxMp + o.maxMp, atk + o.atk, mag + o.mag, def + o.def, spd + o.spd);
  }

  public StatBlock times(int n) {
    return new StatBlock(maxHp * n, maxMp * n, atk * n, mag * n, def * n, spd * n);
  }
}
