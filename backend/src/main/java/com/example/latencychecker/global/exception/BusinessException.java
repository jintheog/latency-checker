package com.example.latencychecker.global.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * "요청이 잘못됐다", "데이터가 없다"처럼 예상 가능한 실패를 알릴 때 던지는 예외.
 * GlobalExceptionHandler 가 받아서 status 와 message 를 그대로 응답한다.
 *
 * 예: throw new BusinessException(HttpStatus.NOT_FOUND, "리전을 찾을 수 없습니다.");
 */
@Getter
public class BusinessException extends RuntimeException {

    private final HttpStatus status;

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
