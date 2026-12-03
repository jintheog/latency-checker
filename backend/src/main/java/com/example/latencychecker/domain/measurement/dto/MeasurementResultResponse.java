package com.example.latencychecker.domain.measurement.dto;

import com.example.latencychecker.domain.measurement.entity.MeasurementResult;
import com.example.latencychecker.domain.measurement.entity.MeasurementStatus;
import com.example.latencychecker.domain.region.entity.Provider;
import com.example.latencychecker.domain.region.entity.Region;

/**
 * 리전 하나의 측정 결과 (화면의 표 한 줄).
 */
public record MeasurementResultResponse(
        Long regionId,
        Provider provider,
        String code,
        String name,
        Double latencyMs,
        MeasurementStatus status
) {
    public static MeasurementResultResponse from(MeasurementResult result) {
        Region region = result.getRegion();
        return new MeasurementResultResponse(
                region.getId(),
                region.getProvider(),
                region.getCode(),
                region.getName(),
                result.getLatencyMs(),
                result.getStatus()
        );
    }
}
