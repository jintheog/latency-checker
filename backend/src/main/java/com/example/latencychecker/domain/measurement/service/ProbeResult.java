package com.example.latencychecker.domain.measurement.service;

import com.example.latencychecker.domain.measurement.entity.MeasurementStatus;

/**
 * LatencyProber 가 엔드포인트 하나를 잰 결과.
 *
 * @param latencyMs 평균 latency(ms). 실패하면 null
 */
public record ProbeResult(Double latencyMs, MeasurementStatus status) {

    public static ProbeResult ok(double latencyMs) {
        return new ProbeResult(latencyMs, MeasurementStatus.OK);
    }

    public static ProbeResult timeout() {
        return new ProbeResult(null, MeasurementStatus.TIMEOUT);
    }

    public static ProbeResult error() {
        return new ProbeResult(null, MeasurementStatus.ERROR);
    }
}
