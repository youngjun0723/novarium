package com.novarium.greenhouse.config;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 온실 쉼터 수치 (game-balance.yml balance.rest, docs/03 §10). 잘못된 값이면 서버 시작 때 실패한다 */
@ConfigurationProperties("balance.rest")
public record RestBalance(int energyCost, int dailyLimit, int dayResetHour, String zone) {

  public RestBalance {
    ZoneId.of(Objects.requireNonNull(zone, "zone"));
    if (energyCost < 1 || dailyLimit < 1 || dayResetHour < 0 || dayResetHour > 23) {
      throw new IllegalStateException("game-balance.yml balance.rest 값이 올바르지 않습니다");
    }
  }

  /** now가 속한 '하루' (zone 기준 dayResetHour에 바뀜) */
  public LocalDate dayOf(Instant now) {
    return now.atZone(ZoneId.of(zone)).minusHours(dayResetHour).toLocalDate();
  }
}
