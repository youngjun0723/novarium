package com.novarium.common.exception;

import java.util.Map;

/** 모든 에러 응답의 형식: { "code": "...", "message": "...", "details": {...} } */
public record ErrorResponse(String code, String message, Map<String, Object> details) {

  public static ErrorResponse of(ErrorCode errorCode) {
    return of(errorCode, Map.of());
  }

  public static ErrorResponse of(ErrorCode errorCode, Map<String, Object> details) {
    return new ErrorResponse(errorCode.name(), errorCode.message(), details);
  }
}
