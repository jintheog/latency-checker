package com.example.latencychecker.domain.region.dto;

import com.example.latencychecker.domain.region.entity.Provider;
import com.example.latencychecker.domain.region.entity.Region;

/**
 * API 응답용 객체. 엔티티를 그대로 내보내지 않고 필요한 값만 골라 담는다.
 */
public record RegionResponse(
        Long id,
        Provider provider,
        String code,
        String name,
        String endpointUrl
) {
    public static RegionResponse from(Region region) {
        return new RegionResponse(
                region.getId(),
                region.getProvider(),
                region.getCode(),
                region.getName(),
                region.getEndpointUrl()
        );
    }
}
