package com.novarium.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 발급한 리프레시 토큰. 원문은 저장하지 않고 SHA-256 해시만 둔다 (DB가 유출돼도 토큰으로 못 씀). 재발급할 때마다 이전 토큰은 폐기(revoked,
 * revokedAt)되고, 폐기된 지 유예 시간이 지난 토큰이 다시 오면 탈취로 보고 그 계정의 토큰을 모두 폐기한다.
 */
@Entity
@Table(name = "refresh_token")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(name = "token_hash", nullable = false, unique = true, length = 64)
  private String tokenHash;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(nullable = false)
  private boolean revoked;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  private RefreshToken(Long accountId, String tokenHash, Instant createdAt, Instant expiresAt) {
    this.accountId = accountId;
    this.tokenHash = tokenHash;
    this.createdAt = createdAt;
    this.expiresAt = expiresAt;
    this.revoked = false;
  }

  public static RefreshToken issue(
      Long accountId, String tokenHash, Instant now, Instant expiresAt) {
    return new RefreshToken(accountId, tokenHash, now, expiresAt);
  }

  /** 만료 시각이 지났거나 같으면 만료 */
  public boolean isExpired(Instant now) {
    return !now.isBefore(expiresAt);
  }

  /** 폐기된 지 grace 이내인가 (응답을 못 받은 클라이언트의 재시도 같은 정상 재사용) */
  public boolean isRevokedWithin(Duration grace, Instant now) {
    return revoked && revokedAt != null && !now.isAfter(revokedAt.plus(grace));
  }
}
