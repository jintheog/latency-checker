package com.example.latencychecker.domain.measurement.service;

import com.example.latencychecker.domain.measurement.dto.MeasurementHistoryResponse;
import com.example.latencychecker.domain.measurement.dto.MeasurementRunResponse;
import com.example.latencychecker.domain.measurement.entity.MeasurementResult;
import com.example.latencychecker.domain.measurement.entity.MeasurementRun;
import com.example.latencychecker.domain.measurement.entity.TriggerType;
import com.example.latencychecker.domain.measurement.repository.MeasurementResultRepository;
import com.example.latencychecker.domain.measurement.repository.MeasurementRunRepository;
import com.example.latencychecker.domain.region.entity.Region;
import com.example.latencychecker.domain.region.repository.RegionRepository;
import com.example.latencychecker.global.common.RedisLock;
import com.example.latencychecker.global.common.ServerInfo;
import com.example.latencychecker.global.exception.BusinessException;
import com.example.latencychecker.global.exception.TooManyRequestsException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MeasurementService {

    /** 이력 조회에서 from 을 생략했을 때 기본 기간 */
    private static final Duration DEFAULT_HISTORY_RANGE = Duration.ofHours(24);

    /** 쿨다운 키. 모든 WAS 가 같은 키를 보므로, 어느 서버로 요청이 가든 쿨다운이 공유된다. */
    private static final String COOLDOWN_KEY = "latency:measurement:cooldown";

    private final RegionRepository regionRepository;
    private final MeasurementRunRepository runRepository;
    private final MeasurementResultRepository resultRepository;
    private final LatencyProber latencyProber;
    private final LatestMeasurementCache latestCache;
    private final RedisLock redisLock;

    /** application.yml 의 measurement.cooldown (기본 30s). final 이 아니라서 생성자 대신 필드에 바로 주입된다. */
    @Value("${measurement.cooldown}")
    private Duration cooldown;

    /**
     * 사용자가 버튼으로 요청한 수동 측정. 쿨다운 중이면 429.
     *
     * 쿨다운은 사용자별이 아니라 "서비스 전체"에 하나다.
     * 측정 결과는 이 서버의 네트워크 상태라서 누가 요청하든 같기 때문에, 30초 안의 다른 사람은 최근 결과를 보면 된다.
     */
    public MeasurementRunResponse measureManually() {
        checkCooldown();
        return measure(TriggerType.MANUAL);
    }

    /**
     * 쿨다운을 잡는다. 이미 잡혀 있으면 429.
     *
     * Redis 에 연결할 수 없으면 쿨다운을 확인할 방법이 없으므로 측정하지 않고 503(잠시 사용할 수 없음)으로 응답한다.
     * Redis 문제는 연결 실패(RedisConnectionFailureException)나 응답 시간 초과(QueryTimeoutException) 등으로 나타나는데,
     * 둘 다 Spring 의 DataAccessException 을 상속하므로 부모 타입 하나로 잡는다.
     */
    private void checkCooldown() {
        boolean acquired;
        long retryAfter = 0;
        try {
            acquired = redisLock.tryAcquire(COOLDOWN_KEY, cooldown);
            if (!acquired) {
                // 올림 처리: 0.3초 남았으면 "1초 후"라고 알려 준다
                retryAfter = Math.max(1, (redisLock.remaining(COOLDOWN_KEY).toMillis() + 999) / 1000);
            }
        } catch (DataAccessException e) {
            log.warn("Redis 에 연결할 수 없어 수동 측정을 거부합니다 ({})", e.toString());
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "일시적으로 측정을 할 수 없습니다. 잠시 후 다시 시도해 주세요.");
        }

        if (!acquired) {
            throw new TooManyRequestsException(
                    "방금 측정이 실행되었습니다. " + retryAfter + "초 후에 다시 시도해 주세요.", retryAfter);
        }
    }

    /**
     * 사용 중인 모든 리전을 동시에 측정하고 결과를 저장한다.
     * (쿨다운/락 확인은 호출하는 쪽 — measureManually(), MeasurementScheduler — 이 한다)
     *
     * 이 메서드에는 일부러 @Transactional 을 붙이지 않았다.
     * 측정은 최대 수십 초 걸리는데, 그동안 DB 트랜잭션(=DB 연결)을 붙잡고 있으면 커넥션이 낭비된다.
     * 그래서 "측정(네트워크)"을 먼저 다 끝낸 뒤, 마지막 save() 한 번으로 짧게 저장한다.
     */
    public MeasurementRunResponse measure(TriggerType triggerType) {
        List<Region> regions = regionRepository.findByEnabledTrueOrderByProviderAscCodeAsc().stream()
                .filter(region -> region.getEndpointUrl() != null && !region.getEndpointUrl().isBlank())
                .toList();

        LocalDateTime startedAt = LocalDateTime.now();
        List<ProbeResult> probes = probeAll(regions);
        LocalDateTime finishedAt = LocalDateTime.now();

        MeasurementRun run = new MeasurementRun(triggerType, ServerInfo.hostname(), startedAt, finishedAt);
        for (int i = 0; i < regions.size(); i++) {
            ProbeResult probe = probes.get(i);
            run.addResult(regions.get(i), probe.tcpMs(), probe.latencyMs(), probe.status());
        }
        runRepository.save(run); // cascade 로 결과들도 함께, 하나의 트랜잭션으로 저장된다

        MeasurementRunResponse response = MeasurementRunResponse.of(run, run.getResults());
        latestCache.put(response); // DB 저장이 끝난 뒤 캐시를 새 결과로 덮어쓴다

        log.info("측정 완료: trigger={}, regions={}, took={}ms",
                triggerType, regions.size(), Duration.between(startedAt, finishedAt).toMillis());
        return response;
    }

    /**
     * 리전마다 가상 스레드(virtual thread)를 하나씩 만들어 동시에 측정한다.
     *
     * 측정 시간의 대부분은 "응답을 기다리는 시간"이다. 순서대로 재면 리전 수만큼 시간이 늘어나지만,
     * 동시에 재면 전체 시간 ≈ 가장 느린 리전 하나의 시간이 된다.
     * 가상 스레드는 아주 가벼워서, 기다리는 작업마다 하나씩 만들어도 부담이 없다 (Java 21).
     */
    private List<ProbeResult> probeAll(List<Region> regions) {
        // try-with-resources: 블록이 끝날 때 executor 가 닫히면서, 시작한 작업이 모두 끝날 때까지 기다린다.
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<ProbeResult>> futures = regions.stream()
                    .map(region -> CompletableFuture.supplyAsync(
                            () -> latencyProber.probe(region.getEndpointUrl()), executor))
                    .toList();

            // join(): 결과가 나올 때까지 기다렸다가 꺼낸다. 순서는 regions 순서 그대로다.
            return futures.stream()
                    .map(CompletableFuture::join)
                    .toList();
        }
    }

    /**
     * 가장 최근 측정 실행 1건의 결과.
     * Redis 캐시에 있으면 DB 를 보지 않고 바로 돌려준다. 없으면 DB 에서 읽고 캐시에 채워 둔다.
     *
     * 캐시에서 바로 끝나는 경우에는 DB 연결이 필요 없으므로 @Transactional 을 붙이지 않았다.
     * (DB 를 읽을 때는 리포지토리 메서드가 각자 짧은 트랜잭션을 연다)
     */
    public MeasurementRunResponse getLatest() {
        Optional<MeasurementRunResponse> cached = latestCache.get();
        if (cached.isPresent()) {
            return cached.get();
        }

        MeasurementRun run = runRepository.findTopByOrderByStartedAtDesc()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "아직 측정 기록이 없습니다."));
        List<MeasurementResult> results = resultRepository.findAllWithRegionByRunId(run.getId());

        MeasurementRunResponse response = MeasurementRunResponse.of(run, results);
        latestCache.put(response);
        return response;
    }

    /**
     * 리전 하나의 기간별 이력.
     *
     * @param from null 이면 to 기준 24시간 전
     * @param to   null 이면 지금
     */
    @Transactional(readOnly = true)
    public List<MeasurementHistoryResponse> getHistory(Long regionId, LocalDateTime from, LocalDateTime to) {
        LocalDateTime end = (to != null) ? to : LocalDateTime.now();
        LocalDateTime start = (from != null) ? from : end.minus(DEFAULT_HISTORY_RANGE);

        if (!start.isBefore(end)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "from 은 to 보다 이전 시각이어야 합니다.");
        }
        if (!regionRepository.existsById(regionId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "리전을 찾을 수 없습니다: " + regionId);
        }

        return resultRepository.findHistory(regionId, start, end).stream()
                .map(MeasurementHistoryResponse::from)
                .toList();
    }

}
