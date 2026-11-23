package com.novarium.magic.config;

import com.novarium.magic.domain.LessonRule;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 수업 수치 (game-balance.yml의 balance.lesson.*). 잘못된 값이면 서버 시작 때 실패한다 */
@ConfigurationProperties("balance.lesson")
public record LessonBalance(
    int energyCost,
    List<Integer> creditCost,
    List<Integer> requiredProgress,
    double sAccuracy,
    Duration sMaxTime,
    double aAccuracy,
    double bAccuracy,
    int sGain,
    int aGain,
    int bGain,
    int mainElementBonus,
    Duration minTime,
    Duration maxTime) {

  public LessonBalance {
    try {
      new LessonRule(
          energyCost,
          creditCost,
          requiredProgress,
          sAccuracy,
          sMaxTime,
          aAccuracy,
          bAccuracy,
          sGain,
          aGain,
          bGain,
          mainElementBonus,
          minTime,
          maxTime);
    } catch (RuntimeException e) {
      throw new IllegalStateException("game-balance.yml balance.lesson: " + e.getMessage(), e);
    }
  }

  public LessonRule rule() {
    return new LessonRule(
        energyCost,
        creditCost,
        requiredProgress,
        sAccuracy,
        sMaxTime,
        aAccuracy,
        bAccuracy,
        sGain,
        aGain,
        bGain,
        mainElementBonus,
        minTime,
        maxTime);
  }
}
