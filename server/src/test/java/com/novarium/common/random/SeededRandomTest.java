package com.novarium.common.random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SeededRandomTest {

  static int[] draw(RandomProvider r, int n, int bound) {
    return IntStream.range(0, n).map(i -> r.nextInt(bound)).toArray();
  }

  @Test
  void 같은_시드면_같은_수열() {
    assertThat(draw(new SeededRandom(42), 50, 100)).isEqualTo(draw(new SeededRandom(42), 50, 100));
  }

  @Test
  void 저장한_상태로_다시_만들면_끊김_없이_이어진다() {
    SeededRandom continuous = new SeededRandom(42);
    int[] expected = draw(continuous, 20, 1000);

    SeededRandom first = new SeededRandom(42);
    int[] head = draw(first, 10, 1000);
    SeededRandom resumed = new SeededRandom(first.state()); // DB에 저장했다가 다시 읽은 상황
    int[] tail = draw(resumed, 10, 1000);

    assertThat(IntStream.concat(IntStream.of(head), IntStream.of(tail)).toArray())
        .isEqualTo(expected);
  }

  @Test
  void 범위_안의_값만_나오고_모든_값이_나온다() {
    SeededRandom r = new SeededRandom(7);
    Set<Integer> seen = new HashSet<>();
    for (int i = 0; i < 2000; i++) {
      int v = r.nextInt(21);
      assertThat(v).isBetween(0, 20);
      seen.add(v);
    }
    assertThat(seen).hasSize(21);
  }

  @Test
  void between은_양끝을_포함한다() {
    SeededRandom r = new SeededRandom(1);
    Set<Integer> seen = new HashSet<>();
    for (int i = 0; i < 500; i++) seen.add(r.between(90, 92));
    assertThat(seen).containsExactlyInAnyOrder(90, 91, 92);
  }

  @Test
  void 범위가_0_이하면_거부() {
    assertThatThrownBy(() -> new SeededRandom(1).nextInt(0))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
