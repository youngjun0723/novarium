package com.novarium.auth.config;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 만료 리프레시 토큰 정리 (novarium.auth.token-cleanup.*, M9-2). 잘못된 값이면 서버 시작 때 실패한다.
 *
 * @param cron 정리 시각 (Spring cron, "-"이면 끔 — test 프로필)
 * @param zone cron을 해석할 시간대
 * @param batchSize 한 번(한 트랜잭션)에 지우는 최대 행 수. 작게 나눠야 잠금·undo 로그가 짧다
 * @param revokedRetention 폐기된 토큰을 만료 뒤에도 남겨 두는 기간 — 그동안 옛 토큰이 다시 오면 탈취로 알아챈다
 */
@ConfigurationProperties("novarium.auth.token-cleanup")
public record TokenCleanupProperties(
    String cron, String zone, int batchSize, Duration revokedRetention) {

  public TokenCleanupProperties {
    if (cron == null || cron.isBlank()) {
      throw new IllegalStateException("novarium.auth.token-cleanup.cron이 필요합니다 (끄려면 \"-\")");
    }
    try {
      ZoneId.of(zone);
    } catch (RuntimeException e) {
      throw new IllegalStateException("novarium.auth.token-cleanup.zone이 올바른 시간대가 아닙니다: " + zone);
    }
    if (batchSize < 1 || batchSize > 10_000) {
      throw new IllegalStateException("novarium.auth.token-cleanup.batch-size는 1~10000");
    }
    if (revokedRetention == null || revokedRetention.isNegative()) {
      throw new IllegalStateException("novarium.auth.token-cleanup.revoked-retention은 0 이상");
    }
  }
}
