package com.example.latencychecker.domain.measurement.scheduler;

import com.example.latencychecker.domain.measurement.entity.TriggerType;
import com.example.latencychecker.domain.measurement.service.MeasurementService;
import com.example.latencychecker.global.common.RedisLock;
import com.example.latencychecker.global.common.ServerInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 10분마다 자동 측정. WAS 가 2대여도 한 회차에 한 대만 측정한다.
 *
 * 동작 순서 (WAS 2대 모두에서 똑같이 일어남):
 *   1) cron 시각(매시 0, 10, 20 ... 분 0초)이 되면 두 서버가 거의 동시에 깨어난다.
 *   2) 둘 다 Redis 락(SET NX)을 잡으려고 시도한다 → 한 대만 성공한다.
 *   3) 성공한 서버만 측정하고, 실패한 서버는 로그만 남기고 끝낸다.
 *
 * 락을 측정이 끝나도 풀지 않고 lock-ttl(기본 5분) 동안 쥐고 있는 이유:
 *   두 서버의 시계는 몇 초씩 어긋날 수 있다. 측정(약 2초)이 끝나자마자 락을 풀면,
 *   시계가 3초 늦은 서버가 그 뒤에 깨어나 락을 잡고 "같은 회차"를 한 번 더 측정해 버린다.
 *   그래서 다음 회차(10분 후) 전까지 충분히 긴 시간 동안 락을 쥐고 있는다.
 *
 * measurement.scheduler.enabled=false 이면 이 클래스 자체가 만들어지지 않는다 (테스트 등).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "measurement.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class MeasurementScheduler {

    private static final String LOCK_KEY = "latency:measurement:scheduler-lock";

    private final MeasurementService measurementService;
    private final RedisLock redisLock;

    @Value("${measurement.scheduler.lock-ttl}")
    private Duration lockTtl;

    @Scheduled(cron = "${measurement.scheduler.cron}")
    public void measureOnSchedule() {
        // 예외가 밖으로 나가도 다음 회차는 정상적으로 돌지만, 원인을 남기기 위해 직접 잡아서 로그를 쓴다.
        try {
            // Redis 가 죽어 있으면 여기서 예외가 나서 이번 회차는 아무도 측정하지 않는다.
            // "중복 측정"보다 "한 회차 빠짐"이 낫다고 보고, 측정을 강행하지 않는다.
            if (!redisLock.tryAcquire(LOCK_KEY, lockTtl)) {
                log.info("자동 측정 건너뜀: 이번 회차는 다른 서버({})가 맡았습니다.",
                        redisLock.owner(LOCK_KEY).orElse("알 수 없음"));
                return;
            }
            log.info("자동 측정 시작: 이번 회차 담당 = {}", ServerInfo.hostname());
            measurementService.measure(TriggerType.SCHEDULED);
        } catch (RuntimeException e) {
            log.error("자동 측정 실패", e);
        }
    }
}
