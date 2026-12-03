package com.example.latencychecker.domain.measurement.dto;

import com.example.latencychecker.domain.measurement.entity.MeasurementResult;
import com.example.latencychecker.domain.measurement.entity.MeasurementRun;
import com.example.latencychecker.domain.measurement.entity.MeasurementStatus;
import com.example.latencychecker.domain.measurement.entity.TriggerType;

import java.time.LocalDateTime;

/**
 * 이력 그래프의 점 하나. (x = measuredAt, y = latencyMs)
 */
public record MeasurementHistoryResponse(
        Long runId,
        LocalDateTime measuredAt,
        Double tcpMs,
        Double latencyMs,
        MeasurementStatus status,
        TriggerType triggerType,
        String measuredBy
) {
    public static MeasurementHistoryResponse from(MeasurementResult result) {
        MeasurementRun run = result.getRun();
        return new MeasurementHistoryResponse(
                run.getId(),
                run.getStartedAt(),
                result.getTcpMs(),
                result.getLatencyMs(),
                result.getStatus(),
                run.getTriggerType(),
                run.getMeasuredBy()
        );
    }
}
