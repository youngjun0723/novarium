package com.novarium.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 통합 테스트용 시계: 지금 시각에서 시작해 advance()로만 앞으로 간다. 3초·60초 같은 시간 경계를 기다리지 않고 확인한다.
 *
 * <p>쓰는 테스트에서 {@code @Import(MutableClock.Config.class)}.
 */
public class MutableClock extends Clock {

  // DB 컬럼 TIMESTAMP(6)와 같은 마이크로초로 자른다: 나노초가 남으면 저장 때 반올림돼 "정확히 60초" 같은 경계 비교가 들쭉날쭉해진다
  private final AtomicReference<Instant> now =
      new AtomicReference<>(Instant.now().truncatedTo(ChronoUnit.MICROS));

  public void advance(Duration duration) {
    now.updateAndGet(t -> t.plus(duration));
  }

  @Override
  public Instant instant() {
    return now.get();
  }

  @Override
  public ZoneId getZone() {
    return ZoneOffset.UTC;
  }

  @Override
  public Clock withZone(ZoneId zone) {
    return this;
  }

  @TestConfiguration
  public static class Config {
    @Bean
    @Primary
    MutableClock mutableClock() {
      return new MutableClock();
    }
  }
}
