package com.novarium.auth.repository;

import com.novarium.auth.domain.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

  Optional<RefreshToken> findByTokenHash(String tokenHash);

  /**
   * 아직 폐기되지 않았을 때만 폐기한다. 같은 토큰으로 동시에 두 요청이 와도 DB가 한 건만 1을 돌려주므로 한쪽만 새 토큰을 받는다 (조건부 UPDATE로 원자적 확인).
   *
   * @return 바뀐 행 수 (1 = 이번 요청이 폐기함, 0 = 이미 폐기됨)
   */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      "update RefreshToken r set r.revoked = true, r.revokedAt = :now"
          + " where r.id = :id and r.revoked = false")
  int revokeIfActive(@Param("id") Long id, @Param("now") Instant now);

  /**
   * 정리할 행을 최대 limit개 지운다 (M9-2, 한 트랜잭션에 한 묶음): 폐기되지 않은 채 만료된 행(expires_at ≤ now), 그리고 폐기된 행은 만료 뒤
   * 보관 기간까지 지난 것(expires_at ≤ revokedCutoff) — 폐기된 토큰은 다시 오면 탈취로 알아채야 해서 더 오래 둔다. 경계는
   * RefreshToken.isExpired와 같다. JPQL에는 LIMIT이 없어 네이티브(MySQL·H2 MySQL 모드), expires_at 인덱스로 범위 스캔.
   * ORDER BY는 H2가 DELETE에서 지원하지 않아 뺐다 — 어느 행부터 지우든 결과는 같고, MySQL 8 기본 binlog_format=ROW는 지운 행 자체를
   * 기록하므로 복제도 어긋나지 않는다(STATEMENT 형식으로 바꾸면 경고가 난다).
   *
   * @return 지운 행 수 (limit보다 작으면 남은 게 없다)
   */
  @Modifying
  @Query(
      value =
          "DELETE FROM refresh_token WHERE expires_at <= :now"
              + " AND (revoked = FALSE OR expires_at <= :revokedCutoff)"
              + " LIMIT :limit",
      nativeQuery = true)
  int deleteExpiredBatch(
      @Param("now") Instant now,
      @Param("revokedCutoff") Instant revokedCutoff,
      @Param("limit") int limit);

  /** 로그아웃: 이 해시의 토큰이 살아 있으면 폐기 (없거나 이미 폐기면 0 — 한 문장이라 동시 로그아웃·재발급과 겹쳐도 안전) */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      "update RefreshToken r set r.revoked = true, r.revokedAt = :now"
          + " where r.tokenHash = :tokenHash and r.revoked = false")
  int revokeIfActiveByHash(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      "update RefreshToken r set r.revoked = true, r.revokedAt = :now"
          + " where r.accountId = :accountId and r.revoked = false")
  int revokeAllByAccountId(@Param("accountId") Long accountId, @Param("now") Instant now);
}
