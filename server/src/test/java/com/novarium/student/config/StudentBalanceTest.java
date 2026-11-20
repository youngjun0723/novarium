package com.novarium.student.config;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novarium.student.domain.Element;
import com.novarium.student.domain.EnergyRule;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/** game-balance.yml 값이 잘못되면 첫 요청이 아니라 서버 시작 때 실패해야 한다. */
class StudentBalanceTest {

  static final List<Element> MVP = List.of(Element.FIRE, Element.FROST);

  @Test
  void 정상_값은_통과한다() {
    assertThatNoException()
        .isThrownBy(() -> new StudentBalance(100, 999_999, 100, 100, Duration.ofMinutes(5), MVP));
  }

  @Test
  void 기력_최대치가_DB_상한을_넘으면_실패() {
    assertThatThrownBy(() -> new StudentBalance(100, 999_999, 100, 150, Duration.ofMinutes(5), MVP))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 초기값이_최대치보다_크면_실패() {
    assertThatThrownBy(() -> new StudentBalance(100, 999_999, 101, 100, Duration.ofMinutes(5), MVP))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new StudentBalance(1_000, 999, 100, 100, Duration.ofMinutes(5), MVP))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 회복_간격이_0이거나_원소_목록이_비면_실패() {
    assertThatThrownBy(() -> new StudentBalance(100, 999_999, 100, 100, Duration.ZERO, MVP))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(
            () -> new StudentBalance(100, 999_999, 100, 100, Duration.ofMinutes(5), null))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 회복_간격이_1ms보다_짧으면_0으로_나누지_않도록_거부() {
    assertThatThrownBy(() -> new EnergyRule(100, Duration.ofNanos(500)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
