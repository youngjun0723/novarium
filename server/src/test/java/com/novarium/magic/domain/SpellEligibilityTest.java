package com.novarium.magic.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.novarium.magic.domain.SpellEligibility.Reason;
import com.novarium.magic.domain.SpellEligibility.Requirement;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 배울 조건 (docs/03 §4.1): 학년·레벨·선행 마법. 이미 배운 마법은 다시 수업하지 않는다 */
class SpellEligibilityTest {

  static final Requirement FIRE_1 = new Requirement("FIRE_1", 1, 1, null);
  static final Requirement FIRE_2 = new Requirement("FIRE_2", 1, 5, "FIRE_1");
  static final Requirement FIRE_3 = new Requirement("FIRE_3", 2, 1, "FIRE_2");

  @Test
  void 조건이_없으면_바로_배울_수_있다() {
    assertThat(SpellEligibility.check(FIRE_1, 1, 1, Set.of())).isEqualTo(Reason.OK);
  }

  @Test
  void 이미_배운_마법() {
    assertThat(SpellEligibility.check(FIRE_1, 1, 1, Set.of("FIRE_1")))
        .isEqualTo(Reason.ALREADY_LEARNED);
  }

  @Test
  void 레벨_조건은_경계값_포함() {
    assertThat(SpellEligibility.check(FIRE_2, 1, 4, Set.of("FIRE_1"))).isEqualTo(Reason.LEVEL);
    assertThat(SpellEligibility.check(FIRE_2, 1, 5, Set.of("FIRE_1"))).isEqualTo(Reason.OK);
  }

  @Test
  void 선행_마법을_먼저_배워야_한다() {
    assertThat(SpellEligibility.check(FIRE_2, 1, 5, Set.of())).isEqualTo(Reason.PREREQUISITE);
  }

  @Test
  void 학년이_먼저_검사된다() {
    // 1학년은 Lv·선행 마법을 갖춰도 3단계를 못 배운다
    assertThat(SpellEligibility.check(FIRE_3, 1, 10, Set.of("FIRE_1", "FIRE_2")))
        .isEqualTo(Reason.YEAR);
    assertThat(SpellEligibility.check(FIRE_3, 2, 10, Set.of("FIRE_1", "FIRE_2")))
        .isEqualTo(Reason.OK);
  }
}
