package com.novarium.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    @NotBlank(message = "이메일을 입력해 주세요") @Size(max = 255) String email,
    @NotBlank(message = "비밀번호를 입력해 주세요") @Size(max = 64) String password) {

  /** 가입과 같은 규칙으로 앞뒤 공백을 지운다 */
  public LoginRequest {
    email = email == null ? null : email.strip();
  }
}
