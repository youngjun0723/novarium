package com.novarium.auth.dto;

/**
 * @param expiresIn access 토큰 수명(초)
 */
public record TokenResponse(
    String tokenType, String accessToken, long expiresIn, String refreshToken) {

  public static TokenResponse bearer(String accessToken, long expiresIn, String refreshToken) {
    return new TokenResponse("Bearer", accessToken, expiresIn, refreshToken);
  }
}
