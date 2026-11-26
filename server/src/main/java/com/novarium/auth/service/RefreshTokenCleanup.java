package com.novarium.auth.service;

import com.novarium.auth.config.TokenCleanupProperties;
import com.novarium.auth.repository.RefreshTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 만료된 리프레시 토큰 행 정리 (M9-2). 재발급마다 행이 하나씩 쌓인다(14일 × 접속 횟수).
 *
 * <ul>
 *   <li><b>폐기되지 않은 채 만료된 행</b>은 바로 지운다 — 다시 와도 401일 뿐 쓸모가 없다.
 *   <li><b>폐기된 행</b>은 만료 뒤에도 revoked-retention(30일)만큼 남긴다. AuthService.refresh는 '폐기됨'을 '만료'보다 먼저
 *       보므로, 옛 토큰이 다시 오면 탈취로 알아채 계정 토큰을 모두 끊는다 — 행을 지우면 이 탐지가 사라진다(M9-2 리뷰). 탐지는 보관 기간이 끝나면 함께 끝난다.
 *   <li><b>나눠서</b> 지운다: batch-size개씩 각자 짧은 트랜잭션으로. 한 문장으로 수십만 행을 지우면 그동안 행 잠금·undo 로그가 커져 로그인·재발급이
 *       기다린다.
 *   <li>서버를 여러 대로 늘리면 각 서버에서 돈다 — 같은 조건의 DELETE라 겹쳐도 결과는 같다(멱등). 한 대만 돌려야 하면 ShedLock 같은 분산 잠금.
 * </ul>
 */
@Component
public class RefreshTokenCleanup {

  private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanup.class);

  private final RefreshTokenRepository tokens;
  private final TransactionTemplate tx;
  private final Clock clock;
  private final int batchSize;
  private final Duration revokedRetention;

  public RefreshTokenCleanup(
      RefreshTokenRepository tokens,
      TransactionTemplate tx,
      Clock clock,
      TokenCleanupProperties props) {
    this.tokens = tokens;
    this.tx = tx;
    this.clock = clock;
    this.batchSize = props.batchSize();
    this.revokedRetention = props.revokedRetention();
  }

  @Scheduled(
      cron = "${novarium.auth.token-cleanup.cron}",
      zone = "${novarium.auth.token-cleanup.zone}")
  void scheduled() {
    purgeExpired();
  }

  /**
   * 지금 시각 기준으로 만료된 행을 모두 지운다. 기준 시각을 처음에 한 번 정해 두므로, 정리하는 동안 새로 만료되는 행 때문에 끝나지 않는 일은 없다.
   *
   * @return 지운 행 수
   */
  public int purgeExpired() {
    Instant now = clock.instant();
    Instant revokedCutoff = now.minus(revokedRetention);
    int total = 0;
    int deleted;
    do {
      deleted =
          Objects.requireNonNullElse(
              tx.execute(status -> tokens.deleteExpiredBatch(now, revokedCutoff, batchSize)), 0);
      total += deleted;
    } while (deleted == batchSize);
    if (total > 0) {
      log.info("만료된 리프레시 토큰 {}개를 정리했습니다", total);
    }
    return total;
  }
}
