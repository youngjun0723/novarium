package com.novarium.student.domain;

import java.time.Duration;

/**
 * 기력 자연 회복 규칙.
 *
 * @param max 최대 기력
 * @param regenInterval 이 간격마다 1 회복. 밀리초 단위로 나누므로 1ms 이상이어야 한다
 */
public record EnergyRule(int max, Duration regenInterval) {

  public EnergyRule {
    if (max <= 0 || regenInterval == null || regenInterval.toMillis() < 1) {
      throw new IllegalArgumentException("기력 규칙이 올바르지 않습니다");
    }
  }
}
