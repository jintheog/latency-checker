package com.example.latencychecker.global.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.Arrays;

/**
 * 모든 컨트롤러에서 발생한 예외를 한곳에서 받아 일정한 형식(ErrorResponse)으로 응답한다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 429. 본문과 함께 "Retry-After: 남은 초" 헤더를 내려 준다 (프론트에서 남은 시간 표시에 사용) */
    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ErrorResponse> handleTooManyRequests(TooManyRequestsException e) {
        return ResponseEntity.status(e.getStatus())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()))
                .body(new ErrorResponse(e.getStatus().value(), e.getMessage()));
    }

    /** 서비스 코드에서 직접 던진 예상 가능한 실패. 예: 리전 없음(404), 잘못된 기간(400) */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException e) {
        return respond(e.getStatus(), e.getMessage());
    }

    /** 요청 파라미터 타입이 맞지 않을 때. 예: /api/regions?provider=ORACLE */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        String message = e.getName() + " 값이 올바르지 않습니다: " + e.getValue();
        Class<?> type = e.getRequiredType();
        if (type != null && type.isEnum()) {
            message += " (가능한 값: " + Arrays.toString(type.getEnumConstants()) + ")";
        } else if (type == Instant.class) {
            message += " (시간대가 붙은 ISO-8601 형식이어야 합니다. 예: 2026-12-03T00:00:00Z 또는 2026-12-03T09:00:00+09:00)";
        }
        return respond(HttpStatus.BAD_REQUEST, message);
    }

    /** 위에서 처리하지 못한 나머지 예외. 내부 정보는 로그에만 남기고 응답에는 숨긴다. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        // 404(없는 주소), 405(지원하지 않는 메서드)처럼 Spring 이 상태 코드를 정해 둔 예외는 그 코드를 그대로 쓴다.
        if (e instanceof org.springframework.web.ErrorResponse springError) {
            HttpStatus status = HttpStatus.valueOf(springError.getStatusCode().value());
            return respond(status, status.getReasonPhrase());
        }
        log.error("처리되지 않은 예외", e);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다.");
    }

    private ResponseEntity<ErrorResponse> respond(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), message));
    }
}
