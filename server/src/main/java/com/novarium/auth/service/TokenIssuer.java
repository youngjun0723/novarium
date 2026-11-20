package com.novarium.auth.service;

import com.novarium.auth.config.JwtProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * 토큰 생성기. access 토큰은 서명된 JWT(무상태 검증), 리프레시 토큰은 추측 불가능한 무작위 문자열(DB에 해시로 저장해 폐기 가능).
 *
 * <p>토큰 난수는 보안용이라 게임용 RandomProvider가 아니라 SecureRandom을 쓴다.
 */
@Component
public class TokenIssuer {

  private static final SecureRandom SECURE_RANDOM = new SecureRandom();
  private static final int REFRESH_TOKEN_BYTES = 32;

  private final JwtEncoder jwtEncoder;
  private final JwtProperties properties;
  private final Clock clock;

  public TokenIssuer(JwtEncoder jwtEncoder, JwtProperties properties, Clock clock) {
    this.jwtEncoder = jwtEncoder;
    this.properties = properties;
    this.clock = clock;
  }

  /** sub = 계정 id, 수명 = accessTtl */
  public String accessToken(Long accountId) {
    Instant now = clock.instant();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(properties.issuer())
            .subject(String.valueOf(accountId))
            .issuedAt(now)
            .expiresAt(now.plus(properties.accessTtl()))
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  public long accessTtlSeconds() {
    return properties.accessTtl().toSeconds();
  }

  public Instant refreshExpiresAt(Instant now) {
    return now.plus(properties.refreshTtl());
  }

  public Duration refreshReuseGrace() {
    return properties.refreshReuseGrace();
  }

  /** 256비트 무작위 값을 URL-safe Base64로 (43자) */
  public String newRefreshToken() {
    byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /** 리프레시 토큰 저장·조회용 SHA-256 해시 (hex 64자) */
  public static String hash(String rawToken) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256을 쓸 수 없습니다", e);
    }
  }
}
