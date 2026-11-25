package com.novarium.common.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 컨트롤러에서 올라온 예외를 통일된 ErrorResponse로 바꾼다. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(BusinessException.class)
  ResponseEntity<ErrorResponse> handleBusiness(BusinessException e) {
    ErrorCode code = e.getErrorCode();
    ResponseEntity.BodyBuilder response = ResponseEntity.status(code.status());
    // 429면 표준 Retry-After 헤더도 (클라이언트·프록시가 본문을 몰라도 기다릴 수 있게)
    Object retryAfter = e.getDetails().get("retryAfterSeconds");
    if (code == ErrorCode.TOO_MANY_ATTEMPTS && retryAfter != null) {
      response.header("Retry-After", String.valueOf(retryAfter));
    }
    return response.body(ErrorResponse.of(code, e.getDetails()));
  }

  /**
   * @Valid 실패: details에 필드별 사유를 담는다
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
    Map<String, Object> details = new LinkedHashMap<>();
    e.getBindingResult()
        .getFieldErrors()
        .forEach(error -> details.putIfAbsent(error.getField(), error.getDefaultMessage()));
    return ResponseEntity.status(ErrorCode.VALIDATION_FAILED.status())
        .body(ErrorResponse.of(ErrorCode.VALIDATION_FAILED, details));
  }

  /** 낙관적 락 충돌: 같은 행을 동시에 고친 요청 중 나중 것 (예: 같은 턴 전투 명령 두 개) */
  @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
  ResponseEntity<ErrorResponse> handleOptimisticLock(ObjectOptimisticLockingFailureException e) {
    return ResponseEntity.status(ErrorCode.CONCURRENT_UPDATE.status())
        .body(ErrorResponse.of(ErrorCode.CONCURRENT_UPDATE));
  }

  /** 경로·쿼리 값의 타입이 틀림 (예: /battles/abc) → 500이 아니라 400 */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
    return ResponseEntity.status(ErrorCode.VALIDATION_FAILED.status())
        .body(ErrorResponse.of(ErrorCode.VALIDATION_FAILED, Map.of(e.getName(), "형식이 올바르지 않습니다")));
  }

  /** JSON 형식 자체가 깨진 요청 */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException e) {
    return ResponseEntity.status(ErrorCode.VALIDATION_FAILED.status())
        .body(ErrorResponse.of(ErrorCode.VALIDATION_FAILED));
  }

  /**
   * 그 밖의 모든 예외. Spring MVC 표준 예외(404, 405, 415 …)는 원래 상태 코드를 유지하고, 나머지는 500으로 응답한다. 내부 메시지는 응답에 넣지
   * 않고 로그로만 남긴다.
   */
  @ExceptionHandler(Exception.class)
  ResponseEntity<ErrorResponse> handleOther(Exception e) {
    if (e instanceof org.springframework.web.ErrorResponse springError) {
      int status = springError.getStatusCode().value();
      ErrorCode code =
          switch (status) {
            case 404 -> ErrorCode.NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            default -> status < 500 ? ErrorCode.BAD_REQUEST : ErrorCode.INTERNAL_ERROR;
          };
      return ResponseEntity.status(status).body(ErrorResponse.of(code));
    }
    log.error("처리되지 않은 예외", e);
    return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.status())
        .body(ErrorResponse.of(ErrorCode.INTERNAL_ERROR));
  }
}
