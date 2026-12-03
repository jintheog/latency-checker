package com.example.latencychecker.domain.measurement.service;

import com.example.latencychecker.domain.measurement.repository.MeasurementResultRepository;
import com.example.latencychecker.domain.measurement.repository.MeasurementRunRepository;
import com.example.latencychecker.domain.region.repository.RegionRepository;
import com.example.latencychecker.global.common.RedisLock;
import com.example.latencychecker.global.exception.BusinessException;
import com.example.latencychecker.global.exception.TooManyRequestsException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 수동 측정의 쿨다운 판단만 확인하는 단위 테스트.
 * Redis 와 DB 는 진짜 대신 Mockito 가 만든 가짜(mock)를 쓴다. → 원하는 상황(Redis 장애 등)을 마음대로 만들 수 있다.
 */
class MeasurementServiceCooldownTest {

    private final RedisLock redisLock = mock(RedisLock.class);
    private final RegionRepository regionRepository = mock(RegionRepository.class);

    private final MeasurementService service = new MeasurementService(
            regionRepository,
            mock(MeasurementRunRepository.class),
            mock(MeasurementResultRepository.class),
            mock(LatencyProber.class),
            mock(LatestMeasurementCache.class),
            redisLock
    );

    @Test
    void Redis_연결_실패면_503이고_측정하지_않는다() {
        when(redisLock.tryAcquire(any(), any()))
                .thenThrow(new RedisConnectionFailureException("Unable to connect to Redis"));

        assertThatThrownBy(service::measureManually)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verifyNoInteractions(regionRepository); // 측정 단계(리전 조회)까지 가지 않았다
    }

    @Test
    void Redis_응답_시간_초과도_503이다() {
        // 실제로 Redis 컨테이너를 멈췄을 때 난 예외가 이것이었다
        when(redisLock.tryAcquire(any(), any()))
                .thenThrow(new QueryTimeoutException("Redis command timed out"));

        assertThatThrownBy(service::measureManually)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verifyNoInteractions(regionRepository);
    }

    @Test
    void 쿨다운_중이면_429와_남은_초를_알려준다() {
        when(redisLock.tryAcquire(any(), any())).thenReturn(false);
        when(redisLock.remaining(any())).thenReturn(Duration.ofMillis(12_300));

        assertThatThrownBy(service::measureManually)
                .isInstanceOfSatisfying(TooManyRequestsException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(e.getRetryAfterSeconds()).isEqualTo(13); // 12.3초 → 올림해서 13초
                });
        verifyNoInteractions(regionRepository);
    }
}
