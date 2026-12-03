package com.example.latencychecker.domain.measurement.service;

import com.example.latencychecker.domain.measurement.entity.MeasurementStatus;

/**
 * LatencyProber 가 엔드포인트 하나를 잰 결과.
 *
 * @param tcpMs     TCP 연결 시간 평균(ms). TCP 측정이 실패하면 null
 * @param latencyMs HTTP 응답 시간 평균(ms). HTTP 측정이 실패하면 null
 * @param status    HTTP 측정 결과 상태 (TCP 결과와는 따로 판단한다)
 */
public record ProbeResult(Double tcpMs, Double latencyMs, MeasurementStatus status) {

    public static ProbeResult ok(Double tcpMs, double latencyMs) {
        return new ProbeResult(tcpMs, latencyMs, MeasurementStatus.OK);
    }

    public static ProbeResult timeout(Double tcpMs) {
        return new ProbeResult(tcpMs, null, MeasurementStatus.TIMEOUT);
    }

    public static ProbeResult error(Double tcpMs) {
        return new ProbeResult(tcpMs, null, MeasurementStatus.ERROR);
    }
}
