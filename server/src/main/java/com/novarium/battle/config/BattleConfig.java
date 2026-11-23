package com.novarium.battle.config;

import com.novarium.battle.domain.BattleEngine;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(BattleBalance.class)
public class BattleConfig {

  /** 상태가 없는 규칙 객체라 하나를 공유한다 */
  @Bean
  BattleEngine battleEngine(BattleBalance balance) {
    return new BattleEngine(balance.rule());
  }
}
