package com.novarium.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.novarium.auth.domain.Account;
import com.novarium.auth.domain.RefreshToken;
import com.novarium.auth.repository.AccountRepository;
import com.novarium.auth.repository.RefreshTokenRepository;
import com.novarium.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 만료 리프레시 토큰 정리 (M9-2): 재발급마다 행이 하나씩 쌓이므로 만료된 행을 지운다. 한 번에 batch-size만큼 나눠 지워 잠금을 짧게 잡는다(여기서는 2개씩).
 * 폐기됐지만 아직 만료되지 않은 행은 남긴다 — 그 토큰이 다시 오면 탈취로 알아채야 하기 때문이다.
 */
@SpringBootTest
@Import(MutableClock.Config.class)
@TestPropertySource(properties = "novarium.auth.token-cleanup.batch-size=2")
class RefreshTokenCleanupTest {

  @Autowired RefreshTokenCleanup cleanup;
  @Autowired RefreshTokenRepository tokens;
  @Autowired AccountRepository accounts;
  @Autowired MutableClock clock;
  @Autowired TransactionTemplate tx;

  Long newAccount() {
    return accounts
        .save(Account.create(UUID.randomUUID() + "@cleanup.dev", "hash", clock.instant()))
        .getId();
  }

  String save(Long accountId, Instant expiresAt, boolean revoked) {
    String hash = TokenIssuer.hash(UUID.randomUUID().toString());
    tokens.save(RefreshToken.issue(accountId, hash, clock.instant(), expiresAt));
    if (revoked) tx.executeWithoutResult(s -> tokens.revokeIfActiveByHash(hash, clock.instant()));
    return hash;
  }

  boolean exists(String hash) {
    return tokens.findByTokenHash(hash).isPresent();
  }

  @Test
  void 폐기되지_않은_채_만료된_토큰은_배치로_나눠_모두_지운다() {
    Long account = newAccount();
    Instant now = clock.instant();
    List<String> expired = new ArrayList<>();
    for (int i = 0; i < 5; i++) {
      expired.add(save(account, now.plus(Duration.ofHours(1)), false));
    }
    String revokedButAlive = save(account, now.plus(Duration.ofDays(14)), true);
    String active = save(account, now.plus(Duration.ofDays(14)), false);

    clock.advance(Duration.ofHours(1)); // 만료 시각과 같으면 만료 (RefreshToken.isExpired와 같은 경계)
    int deleted = cleanup.purgeExpired();

    assertThat(deleted).isGreaterThanOrEqualTo(5);
    assertThat(expired).noneMatch(this::exists);
    assertThat(exists(revokedButAlive)).isTrue();
    assertThat(exists(active)).isTrue();
  }

  /**
   * 폐기된 토큰은 만료 뒤에도 보관 기간(30일)만큼 남긴다 (M9-2 리뷰). refresh는 '폐기됨'을 '만료'보다 먼저 보므로, 만료된 옛 토큰이 다시 와도 탈취로
   * 알아채 공격자가 이어 가던 세션을 끊을 수 있다 — 행을 지우면 그냥 401이 되어 공격자 세션이 살아 남는다.
   */
  @Test
  void 폐기된_토큰은_만료_후_보관_기간까지_남긴다() {
    Long account = newAccount();
    String revoked = save(account, clock.instant().plus(Duration.ofHours(1)), true);

    clock.advance(Duration.ofHours(1));
    cleanup.purgeExpired();
    assertThat(exists(revoked)).as("만료 직후에는 탈취 탐지용으로 남긴다").isTrue();

    clock.advance(Duration.ofDays(30));
    cleanup.purgeExpired();
    assertThat(exists(revoked)).as("보관 기간이 지나면 지운다").isFalse();
  }

  @Test
  void 만료_직전_토큰은_지우지_않는다() {
    Long account = newAccount();
    String almost = save(account, clock.instant().plus(Duration.ofNanos(1_000)), false);

    cleanup.purgeExpired();

    assertThat(exists(almost)).isTrue();
  }
}
