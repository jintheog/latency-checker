package com.example.latencychecker.domain.measurement.controller;

import com.example.latencychecker.domain.measurement.dto.MeasurementHistoryResponse;
import com.example.latencychecker.domain.measurement.dto.MeasurementRunResponse;
import com.example.latencychecker.domain.measurement.entity.TriggerType;
import com.example.latencychecker.domain.measurement.service.MeasurementService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/measurements")
@RequiredArgsConstructor
public class MeasurementController {

    private final MeasurementService measurementService;

    /**
     * POST /api/measurements → 지금 바로 모든 리전 측정 (201 Created)
     * TODO(3단계): Redis 쿨다운 30초, 쿨다운 중이면 429
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MeasurementRunResponse measure() {
        return measurementService.measure(TriggerType.MANUAL);
    }

    /** GET /api/measurements/latest → 가장 최근 측정 결과. 기록이 없으면 404 */
    @GetMapping("/latest")
    public MeasurementRunResponse getLatest() {
        return measurementService.getLatest();
    }

    /**
     * GET /api/measurements/history?regionId=1&from=2026-12-03T00:00:00&to=2026-12-04T00:00:00
     * from, to 는 생략 가능 (기본: 최근 24시간). 형식은 ISO-8601 (yyyy-MM-ddTHH:mm:ss)
     */
    @GetMapping("/history")
    public List<MeasurementHistoryResponse> getHistory(
            @RequestParam Long regionId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to
    ) {
        return measurementService.getHistory(regionId, from, to);
    }
}
