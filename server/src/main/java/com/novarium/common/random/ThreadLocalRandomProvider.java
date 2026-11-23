package com.novarium.common.random;

import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/** 운영용 게임 난수 (전투 시드 뽑기 등). 시드가 정해진 뒤의 판정은 {@link SeededRandom}이 맡는다 */
@Component
public class ThreadLocalRandomProvider implements RandomProvider {

  @Override
  public int nextInt(int bound) {
    return ThreadLocalRandom.current().nextInt(bound);
  }
}
