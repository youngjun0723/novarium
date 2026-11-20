package com.novarium.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 비밀번호의 BCrypt 72바이트 한도(한글은 글자당 3바이트)는 AuthService에서 바이트로 검사한다. */
public record SignupRequest(
    @NotBlank(message = "이메일을 입력해 주세요")
        @Email(message = "이메일 형식이 아닙니다")
        @Size(max = 255, message = "이메일이 너무 깁니다")
        String email,
    @NotBlank(message = "비밀번호를 입력해 주세요") @Size(min = 8, max = 64, message = "비밀번호는 8~64자입니다")
        String password) {

  /** 검증 전에 앞뒤 공백을 지운다 (@Email이 공백 붙은 원문을 거절하지 않게) */
  public SignupRequest {
    email = email == null ? null : email.strip();
  }
}
