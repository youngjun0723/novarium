package com.novarium.common.exception;

import java.util.Map;

/** 도메인 규칙 위반. GlobalExceptionHandler가 ErrorCode에 맞는 HTTP 응답으로 바꾼다. */
public class BusinessException extends RuntimeException {

  private final ErrorCode errorCode;
  private final Map<String, Object> details;

  public BusinessException(ErrorCode errorCode) {
    this(errorCode, Map.of());
  }

  public BusinessException(ErrorCode errorCode, Map<String, Object> details) {
    super(errorCode.message());
    this.errorCode = errorCode;
    this.details = Map.copyOf(details);
  }

  public ErrorCode getErrorCode() {
    return errorCode;
  }

  public Map<String, Object> getDetails() {
    return details;
  }
}
