package com.example.latencychecker.domain.measurement.entity;

/**
 * 측정을 누가 시작했는가.
 */
public enum TriggerType {
    /** 사용자가 버튼을 눌러서 (POST /api/measurements) */
    MANUAL,
    /** 10분마다 자동으로 (MeasurementScheduler) */
    SCHEDULED
}
