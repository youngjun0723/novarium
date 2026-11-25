package com.novarium.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novarium.auth.config.AuthLimitProperties;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.support.MutableClock;
import java.time.Duration;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** 로그인·가입 횟수 제한 (docs/04 §7, M8-2): 무차별 대입을 늦춘다. 시간은 Clock 주입으로 */
class AuthRateLimiterTest {

  final MutableClock clock = new MutableClock();
  final AuthLimitProperties props =
      new AuthLimitProperties(5, 20, Duration.ofMinutes(15), 10, Duration.ofHours(1));
  final AuthRateLimiter limiter = new AuthRateLimiter(props, clock);

  static void blocked(ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TOO_MANY_ATTEMPTS);
              assertThat((Long) e.getDetails().get("retryAfterSeconds")).isPositive();
            });
  }

  void fail(String ip, String email, int times) {
    for (int i = 0; i < times; i++) {
      limiter.checkLogin(ip, email);
      limiter.loginFailed(ip, email);
    }
  }

  @Test
  void 같은_IP_같은_이메일로_5번_틀리면_잠시_막힌다() {
    fail("1.1.1.1", "a@x.dev", 5);
    blocked(() -> limiter.checkLogin("1.1.1.1", "a@x.dev"));
    // 이메일은 대소문자·공백을 무시하고 같은 계정으로 본다 (AuthService와 같은 정규화)
    blocked(() -> limiter.checkLogin("1.1.1.1", " A@X.dev "));
  }

  @Test
  void 남의_계정을_잠그지_못하게_IP와_이메일_쌍으로_센다() {
    fail("6.6.6.6", "victim@x.dev", 5);
    // 공격자 IP에서는 막히지만, 피해자 본인(다른 IP)은 그대로 로그인할 수 있다
    blocked(() -> limiter.checkLogin("6.6.6.6", "victim@x.dev"));
    assertThatCode(() -> limiter.checkLogin("2.2.2.2", "victim@x.dev")).doesNotThrowAnyException();
    assertThatCode(() -> limiter.checkLogin("6.6.6.6", "other@x.dev")).doesNotThrowAnyException();
  }

  @Test
  void 한_IP에서_여러_계정을_합쳐_20번_틀리면_그_IP가_막힌다() {
    for (int i = 0; i < 20; i++) fail("3.3.3.3", "user" + i + "@x.dev", 1);
    blocked(() -> limiter.checkLogin("3.3.3.3", "new@x.dev"));
    assertThatCode(() -> limiter.checkLogin("4.4.4.4", "new@x.dev")).doesNotThrowAnyException();
  }

  @Test
  void 창이_지나면_다시_시도할_수_있다() {
    fail("1.1.1.1", "a@x.dev", 5);
    clock.advance(Duration.ofMinutes(14));
    blocked(() -> limiter.checkLogin("1.1.1.1", "a@x.dev"));
    clock.advance(Duration.ofMinutes(1));
    assertThatCode(() -> limiter.checkLogin("1.1.1.1", "a@x.dev")).doesNotThrowAnyException();
  }

  @Test
  void 로그인에_성공하면_그_쌍의_실패는_지워진다() {
    fail("1.1.1.1", "a@x.dev", 4);
    limiter.loginSucceeded("1.1.1.1", "a@x.dev");
    fail("1.1.1.1", "a@x.dev", 4);
    assertThatCode(() -> limiter.checkLogin("1.1.1.1", "a@x.dev")).doesNotThrowAnyException();
  }

  @Test
  void 가입은_IP당_1시간에_10번() {
    for (int i = 0; i < 10; i++) limiter.checkSignup("5.5.5.5");
    blocked(() -> limiter.checkSignup("5.5.5.5"));
    assertThatCode(() -> limiter.checkSignup("7.7.7.7")).doesNotThrowAnyException();
    clock.advance(Duration.ofHours(1));
    assertThatCode(() -> limiter.checkSignup("5.5.5.5")).doesNotThrowAnyException();
  }

  @Test
  void 다시_시도할_때까지_남은_초는_올림이다() {
    fail("1.1.1.1", "a@x.dev", 5);
    clock.advance(Duration.ofMinutes(14).plusMillis(58_500)); // 1.5초 남음
    assertThatThrownBy(() -> limiter.checkLogin("1.1.1.1", "a@x.dev"))
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> assertThat(e.getDetails().get("retryAfterSeconds")).isEqualTo(2L));
  }

  @Test
  void 기록_수에_상한이_있어_주소를_바꿔_가며_보내도_메모리가_끝없이_늘지_않는다() {
    AuthRateLimiter small = new AuthRateLimiter(props, clock, 100);
    for (int i = 0; i < 300; i++) {
      small.loginFailed("10.0." + (i / 250) + "." + (i % 250), "u" + i + "@x.dev");
    }
    assertThat(small.trackedKeys()).isLessThanOrEqualTo(100);
  }

  @Test
  void 지난_기록은_치워서_메모리가_쌓이지_않는다() {
    for (int i = 0; i < 50; i++) fail("9.9.9." + i, "a@x.dev", 1);
    assertThat(limiter.trackedKeys()).isGreaterThanOrEqualTo(50);
    clock.advance(Duration.ofHours(2));
    limiter.prune();
    assertThat(limiter.trackedKeys()).isZero();
  }
}
