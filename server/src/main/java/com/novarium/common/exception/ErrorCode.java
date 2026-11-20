package com.novarium.common.exception;

import org.springframework.http.HttpStatus;

/** API 에러 코드. 응답의 code 필드에 이름이 그대로 나간다 (docs/04-기술설계.md §4). */
public enum ErrorCode {
  // 공통
  BAD_REQUEST(HttpStatus.BAD_REQUEST, "잘못된 요청입니다"),
  VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다"),
  UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다"),
  NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없습니다"),
  METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다"),
  UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 형식입니다"),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다"),

  // 인증
  INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다"),
  INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요"),
  DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다"),

  // 학생
  STUDENT_NOT_FOUND(HttpStatus.NOT_FOUND, "아직 학생을 만들지 않았습니다"),
  STUDENT_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 학생이 있습니다 (계정당 한 명)");

  private final HttpStatus status;
  private final String message;

  ErrorCode(HttpStatus status, String message) {
    this.status = status;
    this.message = message;
  }

  public HttpStatus status() {
    return status;
  }

  public String message() {
    return message;
  }
}
