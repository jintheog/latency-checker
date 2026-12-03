package com.example.latencychecker.global.exception;

/**
 * 에러가 났을 때 클라이언트에 돌려주는 JSON 형태.
 * 예: { "status": 400, "message": "provider 값이 올바르지 않습니다. ..." }
 */
public record ErrorResponse(int status, String message) {
}
