package com.novarium.common.exception;

import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;

/** DB 제약 위반 구분 도우미. 유니크 경쟁만 비즈니스 에러로 바꾸고, 나머지 위반(FK, CHECK)은 숨기지 않기 위해 쓴다. */
public final class DataIntegrity {

  private DataIntegrity() {}

  /** 위반한 제약 이름이 constraintName인가 (DB 오류 메시지에서 대소문자 무시하고 찾는다) */
  public static boolean violates(DataIntegrityViolationException e, String constraintName) {
    String message = String.valueOf(e.getMostSpecificCause().getMessage());
    return message.toLowerCase(Locale.ROOT).contains(constraintName.toLowerCase(Locale.ROOT));
  }
}
