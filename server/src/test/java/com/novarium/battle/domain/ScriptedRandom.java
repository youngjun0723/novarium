package com.novarium.battle.domain;

import com.novarium.common.random.RandomProvider;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 테스트용 난수: 넣어 둔 값을 차례로 돌려주고, 다 쓰면 가운데 값(bound / 2)을 준다.
 *
 * <p>가운데 값이면 피해 난수 between(90, 110) = 100%, 시작 게이지 between(0, 30) = 15, 몬스터 마법 판정 50 ≥ 33 → 때리기,
 * 대상이 1명이면 0번. 특정 판정만 바꾸고 싶을 때 그 앞까지의 값을 넣는다.
 */
final class ScriptedRandom implements RandomProvider {

  private final Deque<Integer> queue = new ArrayDeque<>();

  ScriptedRandom(int... values) {
    for (int v : values) queue.add(v);
  }

  @Override
  public int nextInt(int bound) {
    if (queue.isEmpty()) return bound / 2;
    int v = queue.poll();
    if (v < 0 || v >= bound) {
      throw new IllegalStateException("스크립트 값 " + v + "이 범위 " + bound + "를 벗어남");
    }
    return v;
  }
}
