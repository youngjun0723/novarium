package com.novarium.auth.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 설정 (novarium.jwt.*). 시크릿은 환경 변수 JWT_SECRET에서 온다 — 코드·저장소에 두지 않는다.
 *
 * @param secret HS256 서명 키. 32바이트 이상
 * @param issuer 토큰 발급자(iss). 검증 때 같은지 확인한다
 * @param accessTtl access 토큰 수명 (기본 30분)
 * @param refreshTtl 리프레시 토큰 수명 (기본 14일)
 * @param refreshReuseGrace 회전으로 폐기된 리프레시 토큰이 이 시간 안에 다시 오면 탈취가 아니라 재시도로 보고 거절만 한다 (기본 10초)
 */
@ConfigurationProperties("novarium.jwt")
public record JwtProperties(
    String secret,
    String issuer,
    Duration accessTtl,
    Duration refreshTtl,
    Duration refreshReuseGrace) {

  public JwtProperties {
    if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
      throw new IllegalStateException(
          "novarium.jwt.secret(JWT_SECRET)은 32바이트 이상이어야 합니다. .env.example을 참고하세요.");
    }
    if (issuer == null || issuer.isBlank()) issuer = "novarium";
    if (accessTtl == null) accessTtl = Duration.ofMinutes(30);
    if (refreshTtl == null) refreshTtl = Duration.ofDays(14);
    if (refreshReuseGrace == null) refreshReuseGrace = Duration.ofSeconds(10);
  }

  public SecretKey secretKey() {
    return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
  }
}
