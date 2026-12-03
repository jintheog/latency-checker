package com.example.latencychecker.domain.measurement.service;

import com.example.latencychecker.domain.measurement.dto.MeasurementRunResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Optional;

/**
 * "가장 최근 측정 결과"를 Redis 에 JSON 문자열로 보관한다.
 *
 * - 측정이 끝나면 put() 으로 새 결과를 바로 덮어쓴다.
 * - GET /api/measurements/latest 는 get() 으로 Redis 를 먼저 보고, 없을 때만 DB 를 조회한다.
 *
 * 캐시는 "있으면 빠르고, 없어도 동작하는" 보조 수단이다.
 * 그래서 Redis 에 문제가 생겨도 예외를 밖으로 던지지 않고 로그만 남긴다. → 조회는 DB 로 계속된다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LatestMeasurementCache {

    private static final String KEY = "latency:measurement:latest";

    /**
     * 자동 측정 간격(10분)보다 길게 둔다. 평소에는 다음 측정이 덮어쓰므로 만료될 일이 없고,
     * 측정이 멈춘 경우에만 만료되어 DB 에서 다시 읽게 된다 (안전장치).
     */
    private static final Duration TTL = Duration.ofMinutes(15);

    private final StringRedisTemplate redisTemplate;
    private final JsonMapper jsonMapper; // Java 객체 ↔ JSON 문자열 변환기 (Spring Boot 가 만들어 둔 것)

    public Optional<MeasurementRunResponse> get() {
        try {
            String json = redisTemplate.opsForValue().get(KEY);
            if (json == null) {
                return Optional.empty();
            }
            return Optional.of(jsonMapper.readValue(json, MeasurementRunResponse.class));
        } catch (RuntimeException e) {
            log.warn("최근 결과 캐시 조회 실패 → DB 에서 조회합니다 ({})", e.toString());
            return Optional.empty();
        }
    }

    public void put(MeasurementRunResponse response) {
        try {
            redisTemplate.opsForValue().set(KEY, jsonMapper.writeValueAsString(response), TTL);
        } catch (RuntimeException e) {
            log.warn("최근 결과 캐시 저장 실패 ({})", e.toString());
        }
    }
}
