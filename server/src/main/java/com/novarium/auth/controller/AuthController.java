package com.novarium.auth.controller;

import com.novarium.auth.dto.LoginRequest;
import com.novarium.auth.dto.RefreshRequest;
import com.novarium.auth.dto.SignupRequest;
import com.novarium.auth.dto.SignupResponse;
import com.novarium.auth.dto.TokenResponse;
import com.novarium.auth.service.AuthRateLimiter;
import com.novarium.auth.service.AuthService;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

  private final AuthService authService;
  private final AuthRateLimiter limiter;

  public AuthController(AuthService authService, AuthRateLimiter limiter) {
    this.authService = authService;
    this.limiter = limiter;
  }

  /** 가입: IP당 횟수 제한 (계정 대량 생성 방지) */
  @PostMapping("/signup")
  public ResponseEntity<SignupResponse> signup(
      @Valid @RequestBody SignupRequest request, HttpServletRequest http) {
    limiter.checkSignup(http.getRemoteAddr());
    return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(request));
  }

  /** 로그인: 막혀 있으면 BCrypt 비교 전에 429, 틀리면 실패로 센다, 맞으면 그 (IP, 이메일)의 실패를 지운다 */
  @PostMapping("/login")
  public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
    String ip = http.getRemoteAddr();
    limiter.checkLogin(ip, request.email());
    try {
      TokenResponse tokens = authService.login(request);
      limiter.loginSucceeded(ip, request.email());
      return tokens;
    } catch (BusinessException e) {
      if (e.getErrorCode() == ErrorCode.INVALID_CREDENTIALS)
        limiter.loginFailed(ip, request.email());
      throw e;
    }
  }

  @PostMapping("/refresh")
  public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
    return authService.refresh(request);
  }

  /** 이 기기에서 로그아웃: 리프레시 토큰 폐기 → 204 (모르는 토큰이어도 204) */
  @PostMapping("/logout")
  public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
    authService.logout(request);
    return ResponseEntity.noContent().build();
  }
}
