package com.novarium.battle.config;

import com.novarium.battle.domain.BattleRule;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 전투 수치 (game-balance.yml의 balance.battle.*). 잘못된 값이면 BattleRule 생성 때(서버 시작 시) 실패한다 */
@ConfigurationProperties("balance.battle")
public record BattleBalance(
    int gaugeFull,
    int startGaugeMax,
    int waitGauge,
    int waitDamagePct,
    int strongPct,
    int weakPct,
    int randomMinPct,
    int randomMaxPct,
    int fleeBasePct,
    int fleePerSpdPct,
    int fleeMinPct,
    int fleeMaxPct,
    int mainElementPowerPct,
    int monsterSpellChancePct) {

  public BattleBalance {
    try {
      new BattleRule(
          gaugeFull,
          startGaugeMax,
          waitGauge,
          waitDamagePct,
          strongPct,
          weakPct,
          randomMinPct,
          randomMaxPct,
          fleeBasePct,
          fleePerSpdPct,
          fleeMinPct,
          fleeMaxPct,
          mainElementPowerPct,
          monsterSpellChancePct);
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("game-balance.yml balance.battle: " + e.getMessage(), e);
    }
  }

  public BattleRule rule() {
    return new BattleRule(
        gaugeFull,
        startGaugeMax,
        waitGauge,
        waitDamagePct,
        strongPct,
        weakPct,
        randomMinPct,
        randomMaxPct,
        fleeBasePct,
        fleePerSpdPct,
        fleeMinPct,
        fleeMaxPct,
        mainElementPowerPct,
        monsterSpellChancePct);
  }
}
