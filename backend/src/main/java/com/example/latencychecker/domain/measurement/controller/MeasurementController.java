package com.example.latencychecker.domain.measurement.controller;

import com.example.latencychecker.domain.measurement.dto.MeasurementHistoryResponse;
import com.example.latencychecker.domain.measurement.dto.MeasurementRunResponse;
import com.example.latencychecker.domain.measurement.service.MeasurementService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/measurements")
@RequiredArgsConstructor
public class MeasurementController {

    private final MeasurementService measurementService;

    /**
     * POST /api/measurements → 지금 바로 모든 리전 측정 (201 Created)
     * 직전 수동 측정 후 30초가 안 지났으면 429 + Retry-After 헤더
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MeasurementRunResponse measure() {
        return measurementService.measureManually();
    }

    /** GET /api/measurements/latest → 가장 최근 측정 결과. 기록이 없으면 404 */
    @GetMapping("/latest")
    public MeasurementRunResponse getLatest() {
        return measurementService.getLatest();
    }

    /**
     * GET /api/measurements/history?regionId=1&from=2026-12-02T15:00:00Z&to=2026-12-03T15:00:00Z
     * from, to 는 생략 가능 (기본: 최근 24시간).
     *
     * 형식: 시간대가 붙은 ISO-8601. 시간대가 없으면 어느 나라 시각인지 알 수 없으므로 400 으로 거절한다.
     *   - UTC:    2026-12-03T00:00:00Z
     *   - 오프셋: 2026-12-03T09:00:00+09:00  (URL 에서는 + 를 %2B 로 써야 한다)
     * Instant 타입은 Spring 이 위 두 형식을 모두 읽어서 "세계 공통의 한 순간"으로 바꿔 준다.
     */
    @GetMapping("/history")
    public List<MeasurementHistoryResponse> getHistory(
            @RequestParam Long regionId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to
    ) {
        return measurementService.getHistory(regionId, from, to);
    }
}
