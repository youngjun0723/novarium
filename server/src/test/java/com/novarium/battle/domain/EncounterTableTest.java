package com.novarium.battle.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novarium.battle.domain.EncounterTable.Entry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 들판 조우표 (docs/03-시스템설계.md §3.1): 가중치로 몬스터 한 종을 고르고 마릿수 범위에서 뽑는다 */
class EncounterTableTest {

  static final EncounterTable ASHWIND =
      EncounterTable.of(
          List.of(
              new Entry("EMBER_NEWT", 50, 1, 3),
              new Entry("ASH_BAT", 35, 1, 2),
              new Entry("LAVA_SNAIL", 15, 1, 1)));

  @ParameterizedTest(name = "가중치 난수 {0} → {1}")
  @CsvSource({
    "0, EMBER_NEWT",
    "49, EMBER_NEWT",
    "50, ASH_BAT",
    "84, ASH_BAT",
    "85, LAVA_SNAIL",
    "99, LAVA_SNAIL"
  })
  void 가중치_구간으로_몬스터를_고른다(int roll, String expected) {
    assertThat(ASHWIND.roll(new ScriptedRandom(roll, 0))).containsOnly(expected);
  }

  @Test
  void 마릿수는_범위_안에서_뽑는다() {
    // between(1, 3) → nextInt(3): 0 → 1마리, 2 → 3마리
    assertThat(ASHWIND.roll(new ScriptedRandom(0, 0))).hasSize(1);
    assertThat(ASHWIND.roll(new ScriptedRandom(0, 2)))
        .containsExactly("EMBER_NEWT", "EMBER_NEWT", "EMBER_NEWT");
    assertThat(ASHWIND.roll(new ScriptedRandom(85))).containsExactly("LAVA_SNAIL");
  }

  @Test
  void 가중치_합을_알려_준다() {
    assertThat(ASHWIND.totalWeight()).isEqualTo(100);
  }

  @Test
  void 잘못된_조우표는_만들_수_없다() {
    assertThatThrownBy(() -> EncounterTable.of(List.of()))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Entry("EMBER_NEWT", 0, 1, 1))
        .as("가중치 0")
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Entry("EMBER_NEWT", 1, 0, 1))
        .as("0마리")
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Entry("EMBER_NEWT", 1, 2, 4))
        .as("적은 최대 3마리")
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Entry("EMBER_NEWT", 1, 2, 1))
        .as("min > max")
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            EncounterTable.of(
                List.of(new Entry("EMBER_NEWT", 1, 1, 1), new Entry("EMBER_NEWT", 1, 1, 1))))
        .as("같은 몬스터 두 줄")
        .isInstanceOf(IllegalArgumentException.class);
  }
}
