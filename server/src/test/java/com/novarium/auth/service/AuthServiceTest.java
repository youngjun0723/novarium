package com.novarium.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.novarium.auth.config.JwtConfig;
import com.novarium.auth.config.JwtProperties;
import com.novarium.auth.domain.Account;
import com.novarium.auth.domain.RefreshToken;
import com.novarium.auth.dto.LoginRequest;
import com.novarium.auth.dto.RefreshRequest;
import com.novarium.auth.dto.SignupRequest;
import com.novarium.auth.dto.TokenResponse;
import com.novarium.auth.repository.AccountRepository;
import com.novarium.auth.repository.RefreshTokenRepository;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  static final Instant NOW = Instant.parse("2026-11-20T03:00:00Z");
  static final String SECRET = "test-secret-test-secret-test-secret-0123456789";
  static final Duration GRACE = Duration.ofSeconds(10);

  @Mock AccountRepository accountRepository;
  @Mock RefreshTokenRepository refreshTokenRepository;

  final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
  final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
  final JwtProperties properties =
      new JwtProperties(SECRET, "novarium", Duration.ofMinutes(30), Duration.ofDays(14), GRACE);
  final JwtConfig jwtConfig = new JwtConfig();
  final JwtDecoder decoder = jwtConfig.jwtDecoder(properties, clock);

  AuthService authService;

  @BeforeEach
  void setUp() {
    TokenIssuer tokenIssuer = new TokenIssuer(jwtConfig.jwtEncoder(properties), properties, clock);
    authService =
        new AuthService(
            accountRepository, refreshTokenRepository, passwordEncoder, tokenIssuer, clock);
  }

  Account savedAccount(long id, String email, String rawPassword) {
    Account account = Account.create(email, passwordEncoder.encode(rawPassword), NOW);
    ReflectionTestUtils.setField(account, "id", id);
    return account;
  }

  void assertErrorCode(Runnable action, ErrorCode expected) {
    assertThatThrownBy(action::run)
        .isInstanceOf(BusinessException.class)
        .extracting("errorCode")
        .isEqualTo(expected);
  }

  @Nested
  class 회원가입 {

    @Test
    void 이메일은_소문자로_정규화하고_비밀번호는_해시로_저장한다() {
      given(accountRepository.existsByEmail("mage@novarium.dev")).willReturn(false);
      given(accountRepository.saveAndFlush(any(Account.class)))
          .willAnswer(inv -> {
            Account a = inv.getArgument(0);
            ReflectionTestUtils.setField(a, "id", 1L);
            return a;
          });

      var response = authService.signup(new SignupRequest("  Mage@Novarium.dev ", "password123"));

      assertThat(response.accountId()).isEqualTo(1L);
      assertThat(response.email()).isEqualTo("mage@novarium.dev");
      var captor = ArgumentCaptor.forClass(Account.class);
      verify(accountRepository).saveAndFlush(captor.capture());
      assertThat(captor.getValue().getPasswordHash()).isNotEqualTo("password123");
      assertThat(passwordEncoder.matches("password123", captor.getValue().getPasswordHash()))
          .isTrue();
    }

    @Test
    void 이미_가입된_이메일이면_DUPLICATE_EMAIL() {
      given(accountRepository.existsByEmail("mage@novarium.dev")).willReturn(true);

      assertErrorCode(
          () -> authService.signup(new SignupRequest("mage@novarium.dev", "pw12345678")),
          ErrorCode.DUPLICATE_EMAIL);
      verify(accountRepository, never()).saveAndFlush(any());
    }

    @Test
    void 동시에_가입해서_유니크_제약에_걸려도_DUPLICATE_EMAIL() {
      given(accountRepository.existsByEmail("mage@novarium.dev")).willReturn(false);
      given(accountRepository.saveAndFlush(any(Account.class)))
          .willThrow(new DataIntegrityViolationException("uk_account_email"));

      assertErrorCode(
          () -> authService.signup(new SignupRequest("mage@novarium.dev", "pw12345678")),
          ErrorCode.DUPLICATE_EMAIL);
    }

    @Test
    void 비밀번호가_UTF8로_72바이트를_넘으면_VALIDATION_FAILED() {
      // 한글 25자 = 75바이트: 글자 수 검사(64자)는 통과하지만 BCrypt 한도(72바이트)를 넘는다
      String longKorean = "가".repeat(25);

      assertErrorCode(
          () -> authService.signup(new SignupRequest("mage@novarium.dev", longKorean)),
          ErrorCode.VALIDATION_FAILED);
      verify(accountRepository, never()).saveAndFlush(any());
    }
  }

  @Nested
  class 로그인 {

    @Test
    void 성공하면_30분짜리_access_토큰과_리프레시_토큰을_준다() {
      given(accountRepository.findByEmail("mage@novarium.dev"))
          .willReturn(Optional.of(savedAccount(7L, "mage@novarium.dev", "password123")));
      given(refreshTokenRepository.save(any(RefreshToken.class)))
          .willAnswer(inv -> inv.getArgument(0));

      TokenResponse tokens =
          authService.login(new LoginRequest("MAGE@novarium.dev", "password123"));

      Jwt jwt = decoder.decode(tokens.accessToken());
      assertThat(jwt.getSubject()).isEqualTo("7");
      assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
      assertThat(tokens.expiresIn()).isEqualTo(1800);
      assertThat(tokens.refreshToken()).hasSizeGreaterThanOrEqualTo(40);
    }

    @Test
    void 리프레시_토큰은_원문이_아니라_해시로_저장한다() {
      given(accountRepository.findByEmail("mage@novarium.dev"))
          .willReturn(Optional.of(savedAccount(7L, "mage@novarium.dev", "password123")));
      given(refreshTokenRepository.save(any(RefreshToken.class)))
          .willAnswer(inv -> inv.getArgument(0));

      TokenResponse tokens =
          authService.login(new LoginRequest("mage@novarium.dev", "password123"));

      var captor = ArgumentCaptor.forClass(RefreshToken.class);
      verify(refreshTokenRepository).save(captor.capture());
      RefreshToken stored = captor.getValue();
      assertThat(stored.getTokenHash()).isEqualTo(TokenIssuer.hash(tokens.refreshToken()));
      assertThat(stored.getTokenHash()).isNotEqualTo(tokens.refreshToken());
      assertThat(stored.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(14)));
    }

    @Test
    void 비밀번호가_틀리면_INVALID_CREDENTIALS() {
      given(accountRepository.findByEmail("mage@novarium.dev"))
          .willReturn(Optional.of(savedAccount(7L, "mage@novarium.dev", "password123")));

      assertErrorCode(
          () -> authService.login(new LoginRequest("mage@novarium.dev", "wrong-password")),
          ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void 없는_이메일도_같은_INVALID_CREDENTIALS로_가입_여부를_숨긴다() {
      given(accountRepository.findByEmail("ghost@novarium.dev")).willReturn(Optional.empty());

      assertErrorCode(
          () -> authService.login(new LoginRequest("ghost@novarium.dev", "password123")),
          ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void 비밀번호가_72바이트를_넘으면_예외_대신_INVALID_CREDENTIALS() {
      assertErrorCode(
          () -> authService.login(new LoginRequest("mage@novarium.dev", "가".repeat(25))),
          ErrorCode.INVALID_CREDENTIALS);
    }
  }

  @Nested
  class 토큰_재발급 {

    final String raw = "raw-refresh-token-value-0123456789abcdefghij";

    RefreshToken active(Instant expiresAt) {
      RefreshToken token =
          RefreshToken.issue(7L, TokenIssuer.hash(raw), NOW.minusSeconds(60), expiresAt);
      ReflectionTestUtils.setField(token, "id", 3L);
      return token;
    }

    RefreshToken revokedAt(Instant revokedAt) {
      RefreshToken token = active(NOW.plus(Duration.ofDays(1)));
      ReflectionTestUtils.setField(token, "revoked", true);
      ReflectionTestUtils.setField(token, "revokedAt", revokedAt);
      return token;
    }

    @Test
    void 유효하면_이전_토큰을_폐기하고_새_토큰_쌍을_준다() {
      given(refreshTokenRepository.findByTokenHash(TokenIssuer.hash(raw)))
          .willReturn(Optional.of(active(NOW.plus(Duration.ofDays(1)))));
      given(refreshTokenRepository.revokeIfActive(3L, NOW)).willReturn(1);
      given(refreshTokenRepository.save(any(RefreshToken.class)))
          .willAnswer(inv -> inv.getArgument(0));

      TokenResponse tokens = authService.refresh(new RefreshRequest(raw));

      assertThat(decoder.decode(tokens.accessToken()).getSubject()).isEqualTo("7");
      assertThat(tokens.refreshToken()).isNotEqualTo(raw);
      verify(refreshTokenRepository).revokeIfActive(3L, NOW);
    }

    @Test
    void 모르는_토큰이면_INVALID_REFRESH_TOKEN() {
      given(refreshTokenRepository.findByTokenHash(any())).willReturn(Optional.empty());

      assertErrorCode(
          () -> authService.refresh(new RefreshRequest(raw)), ErrorCode.INVALID_REFRESH_TOKEN);
    }

    @Test
    void 만료된_토큰이면_INVALID_REFRESH_TOKEN() {
      given(refreshTokenRepository.findByTokenHash(TokenIssuer.hash(raw)))
          .willReturn(Optional.of(active(NOW)));

      assertErrorCode(
          () -> authService.refresh(new RefreshRequest(raw)), ErrorCode.INVALID_REFRESH_TOKEN);
      verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void 폐기된_지_유예_시간이_지난_토큰이_오면_탈취로_보고_계정의_토큰을_모두_폐기한다() {
      given(refreshTokenRepository.findByTokenHash(TokenIssuer.hash(raw)))
          .willReturn(Optional.of(revokedAt(NOW.minus(GRACE).minusSeconds(1))));

      assertErrorCode(
          () -> authService.refresh(new RefreshRequest(raw)), ErrorCode.INVALID_REFRESH_TOKEN);
      verify(refreshTokenRepository).revokeAllByAccountId(7L, NOW);
      verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void 폐기_직후_유예_시간_안의_재사용은_거절만_하고_다른_세션은_살려_둔다() {
      // 응답을 못 받은 클라이언트의 재시도 같은 정상 상황
      given(refreshTokenRepository.findByTokenHash(TokenIssuer.hash(raw)))
          .willReturn(Optional.of(revokedAt(NOW.minusSeconds(3))));

      assertErrorCode(
          () -> authService.refresh(new RefreshRequest(raw)), ErrorCode.INVALID_REFRESH_TOKEN);
      verify(refreshTokenRepository, never()).revokeAllByAccountId(anyLong(), any());
    }

    @Test
    void 동시에_같은_토큰으로_재발급하면_늦은_쪽만_거절하고_먼저_발급된_토큰은_살려_둔다() {
      given(refreshTokenRepository.findByTokenHash(TokenIssuer.hash(raw)))
          .willReturn(Optional.of(active(NOW.plus(Duration.ofDays(1)))));
      // 다른 요청(같은 사용자의 다른 탭)이 먼저 폐기해서 조건부 UPDATE가 0건
      given(refreshTokenRepository.revokeIfActive(eq(3L), any())).willReturn(0);

      assertErrorCode(
          () -> authService.refresh(new RefreshRequest(raw)), ErrorCode.INVALID_REFRESH_TOKEN);
      verify(refreshTokenRepository, never()).revokeAllByAccountId(anyLong(), any());
      verify(refreshTokenRepository, never()).save(any());
    }
  }
}
