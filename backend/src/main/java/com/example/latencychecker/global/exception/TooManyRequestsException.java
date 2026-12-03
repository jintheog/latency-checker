package com.example.latencychecker.global.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 너무 자주 요청했을 때(429). 몇 초 뒤에 다시 시도하면 되는지 함께 알려 준다.
 * GlobalExceptionHandler 가 retryAfterSeconds 를 HTTP 표준 헤더 "Retry-After" 로 내려 준다.
 */
@Getter
public class TooManyRequestsException extends BusinessException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, message);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
