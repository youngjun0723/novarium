package com.novarium.magic.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** 학습 진행도: 필요량에 닿으면 습득 (docs/03 §4.2) */
class SpellProgressTest {

  static final Instant T0 = Instant.parse("2026-11-24T03:00:00Z");

  @Test
  void 필요량에_닿는_순간_습득하고_한_번만_알린다() {
    SpellProgress p = SpellProgress.start(1L, "FIRE_1");

    assertThat(p.add(3, 4, T0)).isFalse();
    assertThat(p.isLearned()).isFalse();
    assertThat(p.getProgress()).isEqualTo(3);

    assertThat(p.add(2, 4, T0.plusSeconds(60))).as("이번에 새로 습득").isTrue();
    assertThat(p.isLearned()).isTrue();
    assertThat(p.getProgress()).as("필요량에서 자른다").isEqualTo(4);
    assertThat(p.getLearnedAt()).isEqualTo(T0.plusSeconds(60));

    assertThat(p.add(3, 4, T0.plusSeconds(120))).as("이미 습득").isFalse();
    assertThat(p.getLearnedAt()).isEqualTo(T0.plusSeconds(60));
  }

  @Test
  void C_등급은_진행도_0() {
    SpellProgress p = SpellProgress.start(1L, "FIRE_1");

    assertThat(p.add(0, 4, T0)).isFalse();
    assertThat(p.getProgress()).isZero();
  }

  @Test
  void 음수는_거부() {
    assertThatThrownBy(() -> SpellProgress.start(1L, "FIRE_1").add(-1, 4, T0))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
