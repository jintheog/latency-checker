package com.example.latencychecker.domain.measurement.entity;

/**
 * 리전 하나를 측정한 결과 상태.
 */
public enum MeasurementStatus {
    /** 응답을 받음. HTTP 상태 코드(403, 404 등)는 상관없다 — 네트워크 왕복 시간만 재기 때문. */
    OK,
    /** 5초 안에 연결 또는 응답이 오지 않음 */
    TIMEOUT,
    /** 그 밖의 실패 (DNS 실패, 연결 거부, 잘못된 주소 등) */
    ERROR
}
