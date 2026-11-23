package com.novarium.common.random;

/** 게임용 난수. 주입해서 테스트에서 고정한다 (CLAUDE.md). 토큰 같은 보안용 난수는 이것이 아니라 SecureRandom을 쓴다. */
public interface RandomProvider {

  /** 0 이상 bound 미만 */
  int nextInt(int bound);

  /** min 이상 max 이하 */
  default int between(int min, int max) {
    if (max < min) throw new IllegalArgumentException("max < min");
    return min + nextInt(max - min + 1);
  }
}
