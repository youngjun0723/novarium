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

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      "update RefreshToken r set r.revoked = true, r.revokedAt = :now"
          + " where r.accountId = :accountId and r.revoked = false")
  int revokeAllByAccountId(@Param("accountId") Long accountId, @Param("now") Instant now);
}
