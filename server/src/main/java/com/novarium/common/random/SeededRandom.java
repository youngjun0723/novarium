package com.novarium.common.random;

/**
 * 시드로 결정되는 난수 (SplitMix64). 같은 시드 → 같은 수열.
 *
 * <p>내부 상태가 long 하나라 전투 상태와 함께 DB에 저장했다가 {@code new SeededRandom(state())}로 끊김 없이 이어서 뽑을 수 있다.
 * java.util.Random은 내부 상태를 꺼낼 수 없어서 "저장 후 이어하기"가 안 된다.
 */
public final class SeededRandom implements RandomProvider {

  private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

  private long state;

  public SeededRandom(long state) {
    this.state = state;
  }

  /** 저장용 현재 상태 */
  public long state() {
    return state;
  }

  @Override
  public int nextInt(int bound) {
    if (bound <= 0) throw new IllegalArgumentException("bound는 양수여야 합니다");
    // 31비트 난수에서 거절 샘플링: 나머지 연산의 편향이 없다 (java.util.Random#nextInt와 같은 방식)
    int r = next31();
    int m = bound - 1;
    if ((bound & m) == 0) return (int) ((bound * (long) r) >> 31);
    for (int u = r; u - (r = u % bound) + m < 0; ) {
      u = next31();
    }
    return r;
  }

  private int next31() {
    return (int) (nextLong() >>> 33);
  }

  private long nextLong() {
    long z = (state += GOLDEN_GAMMA);
    z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
    z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
    return z ^ (z >>> 31);
  }
}
