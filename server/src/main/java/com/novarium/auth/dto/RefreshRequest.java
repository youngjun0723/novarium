package com.novarium.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshRequest(
    @NotBlank(message = "리프레시 토큰이 필요합니다") @Size(max = 128) String refreshToken) {}
