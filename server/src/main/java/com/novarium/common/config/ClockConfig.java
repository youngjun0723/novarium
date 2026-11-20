package com.novarium.common.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 현재 시각은 항상 이 Clock으로 얻는다. 테스트에서는 Clock.fixed로 바꿔 시간을 고정한다. */
@Configuration
public class ClockConfig {

  @Bean
  Clock clock() {
    return Clock.system(ZoneId.of("Asia/Seoul"));
  }
}
