package com.example.latencychecker.domain.measurement.dto;

import com.example.latencychecker.domain.measurement.entity.MeasurementResult;
import com.example.latencychecker.domain.measurement.entity.MeasurementRun;
import com.example.latencychecker.domain.measurement.entity.TriggerType;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * 측정 1회 실행 결과. POST /api/measurements 와 GET /api/measurements/latest 의 응답.
 * results 는 빠른 순으로 정렬되어 있고, 실패한 리전(latencyMs = null)은 맨 뒤에 온다.
 */
public record MeasurementRunResponse(
        Long runId,
        TriggerType triggerType,
        String measuredBy,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        List<MeasurementResultResponse> results
) {
    private static final Comparator<MeasurementResultResponse> FASTEST_FIRST =
            Comparator.comparing(MeasurementResultResponse::latencyMs,
                    Comparator.nullsLast(Comparator.naturalOrder()));

    public static MeasurementRunResponse of(MeasurementRun run, List<MeasurementResult> results) {
        List<MeasurementResultResponse> sorted = results.stream()
                .map(MeasurementResultResponse::from)
                .sorted(FASTEST_FIRST)
                .toList();

        return new MeasurementRunResponse(
                run.getId(),
                run.getTriggerType(),
                run.getMeasuredBy(),
                run.getStartedAt(),
                run.getFinishedAt(),
                sorted
        );
    }
}
