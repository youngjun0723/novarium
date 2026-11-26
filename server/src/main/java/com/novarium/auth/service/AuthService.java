package com.novarium.auth.service;

import com.novarium.auth.domain.Account;
import com.novarium.auth.domain.RefreshToken;
import com.novarium.auth.dto.LoginRequest;
import com.novarium.auth.dto.RefreshRequest;
import com.novarium.auth.dto.SignupRequest;
import com.novarium.auth.dto.SignupResponse;
import com.novarium.auth.dto.TokenResponse;
import com.novarium.auth.repository.AccountRepository;
import com.novarium.auth.repository.RefreshTokenRepository;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.DataIntegrity;
import com.novarium.common.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원가입·로그인·토큰 재발급. */
@Service
public class AuthService {

  /** BCrypt는 비밀번호를 72바이트까지만 받는다 (넘으면 예외) */
  static final int BCRYPT_MAX_BYTES = 72;

  private final AccountRepository accountRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final PasswordEncoder passwordEncoder;
  private final TokenIssuer tokenIssuer;
  private final Clock clock;

  /** 없는 이메일로 로그인할 때도 BCrypt 비교를 한 번 해서 응답 시간으로 가입 여부를 알 수 없게 한다 */
  private final String dummyHash;

  public AuthService(
      AccountRepository accountRepository,
      RefreshTokenRepository refreshTokenRepository,
      PasswordEncoder passwordEncoder,
      TokenIssuer tokenIssuer,
      Clock clock) {
    this.accountRepository = accountRepository;
    this.refreshTokenRepository = refreshTokenRepository;
    this.passwordEncoder = passwordEncoder;
    this.tokenIssuer = tokenIssuer;
    this.clock = clock;
    this.dummyHash = passwordEncoder.encode("novarium-dummy-password");
  }

  @Transactional
  public SignupResponse signup(SignupRequest request) {
    if (exceedsBcryptLimit(request.password())) {
      throw new BusinessException(
          ErrorCode.VALIDATION_FAILED,
          Map.of("password", "비밀번호가 너무 깁니다 (UTF-8 " + BCRYPT_MAX_BYTES + "바이트 이하)"));
    }
    String email = normalize(request.email());
    if (accountRepository.existsByEmail(email)) {
      throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
    }
    try {
      // 동시에 같은 이메일로 가입하면 existsByEmail을 둘 다 통과할 수 있다 → 유니크 제약이 최종 방어선
      Account account =
          accountRepository.saveAndFlush(
              Account.create(email, passwordEncoder.encode(request.password()), clock.instant()));
      return new SignupResponse(account.getId(), account.getEmail());
    } catch (DataIntegrityViolationException e) {
      if (DataIntegrity.violates(e, "uk_account_email")) {
        throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
      }
      throw e;
    }
  }

  /**
   * 트랜잭션을 걸지 않는다: BCrypt 비교(~100ms) 동안 DB 커넥션을 잡고 있으면 로그인 폭주 때 커넥션 풀이 마른다. 쓰기는 토큰 저장 한 번뿐이라 리포지토리
   * 기본 트랜잭션으로 충분하다.
   */
  public TokenResponse login(LoginRequest request) {
    if (exceedsBcryptLimit(request.password())) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }
    Account account = accountRepository.findByEmail(normalize(request.email())).orElse(null);
    String hash = account != null ? account.getPasswordHash() : dummyHash;
    boolean matches = passwordEncoder.matches(request.password(), hash);
    if (account == null || !matches) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }
    return issueTokens(account.getId());
  }

  /**
   * 리프레시 토큰 회전. 실패해도 "모두 폐기"는 남아야 하므로 BusinessException에 롤백하지 않는다.
   *
   * <ul>
   *   <li>정상: 이전 토큰 폐기 + 새 토큰 쌍
   *   <li>동시 요청(다른 탭)에서 한발 늦음, 또는 폐기 직후 유예 시간 안의 재시도: 거절만 (세션 유지)
   *   <li>유예 시간이 지난 폐기 토큰 재사용: 탈취로 보고 계정의 토큰 전부 폐기
   * </ul>
   */
  @Transactional(noRollbackFor = BusinessException.class)
  public TokenResponse refresh(RefreshRequest request) {
    Instant now = clock.instant();
    RefreshToken token =
        refreshTokenRepository
            .findByTokenHash(TokenIssuer.hash(request.refreshToken()))
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

    if (token.isRevoked()) {
      if (!token.isRevokedWithin(tokenIssuer.refreshReuseGrace(), now)) {
        // 오래전에 바꿔 준 토큰이 다시 왔다 = 누군가 옛 토큰을 갖고 있다 → 그 계정의 세션을 모두 끊는다
        refreshTokenRepository.revokeAllByAccountId(token.getAccountId(), now);
      }
      throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
    }
    if (token.isExpired(now)) {
      throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
    }
    if (refreshTokenRepository.revokeIfActive(token.getId(), now) == 0) {
      // 같은 토큰으로 온 다른 요청(같은 사용자의 다른 탭)이 방금 회전시켰다 → 이쪽만 거절
      throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
    }
    return issueTokens(token.getAccountId());
  }

  /**
   * 로그아웃 (M9-1): 이 리프레시 토큰만 폐기한다. 없거나 이미 폐기된 토큰이어도 조용히 끝낸다 — 여러 번 불러도 결과가 같고(멱등), 토큰이 있는지 알려 주지
   * 않는다. 회전된 옛 토큰이 와도 '탈취'로 보고 모두 끊지 않는다: 로그아웃은 새 토큰을 주지 않아 공격자에게 이득이 없고, 응답을 못 받은 클라이언트의 정상적인 경우가
   * 더 흔하다. access 토큰(JWT)은 무상태라 만료(30분)까지는 유효하다.
   */
  @Transactional
  public void logout(RefreshRequest request) {
    refreshTokenRepository.revokeIfActiveByHash(
        TokenIssuer.hash(request.refreshToken()), clock.instant());
  }

  private TokenResponse issueTokens(Long accountId) {
    Instant now = clock.instant();
    String refreshToken = tokenIssuer.newRefreshToken();
    refreshTokenRepository.save(
        RefreshToken.issue(
            accountId, TokenIssuer.hash(refreshToken), now, tokenIssuer.refreshExpiresAt(now)));
    return TokenResponse.bearer(
        tokenIssuer.accessToken(accountId), tokenIssuer.accessTtlSeconds(), refreshToken);
  }

  private static boolean exceedsBcryptLimit(String password) {
    return password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
  }

  private static String normalize(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }
}
