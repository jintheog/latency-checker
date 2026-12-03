package com.example.latencychecker.domain.measurement.dto;

import com.example.latencychecker.domain.measurement.entity.MeasurementResult;
import com.example.latencychecker.domain.measurement.entity.MeasurementRun;
import com.example.latencychecker.domain.measurement.entity.TriggerType;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * 측정 1회 실행 결과. POST /api/measurements 와 GET /api/measurements/latest 의 응답.
 * results 는 TCP 연결 시간(tcpMs)이 빠른 순으로 정렬되어 있고, TCP 측정에 실패한 리전(tcpMs = null)은 맨 뒤에 온다.
 *
 * 왜 HTTP 가 아니라 TCP 기준인가:
 *   HTTP 응답 시간에는 서버 처리 시간이 섞이고, 그 시간은 엔드포인트마다 다르다(DynamoDB vs EC2 API).
 *   이 앱의 목적은 "네트워크 거리" 비교이므로, 서버가 관여하지 않는 TCP 연결 시간으로 줄을 세운다.
 */
public record MeasurementRunResponse(
        Long runId,
        TriggerType triggerType,
        String measuredBy,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        List<MeasurementResultResponse> results
) {
    /** 1순위: tcpMs 빠른 순 (null 은 맨 뒤) / 2순위(tcpMs 가 같거나 둘 다 null 일 때): latencyMs 빠른 순 */
    private static final Comparator<MeasurementResultResponse> FASTEST_FIRST =
            Comparator.comparing(MeasurementResultResponse::tcpMs,
                            Comparator.nullsLast(Comparator.<Double>naturalOrder()))
                    .thenComparing(MeasurementResultResponse::latencyMs,
                            Comparator.nullsLast(Comparator.<Double>naturalOrder()));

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
