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
import com.example.latencychecker.global.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MeasurementService {

    /** 이력 조회에서 from 을 생략했을 때 기본 기간 */
    private static final Duration DEFAULT_HISTORY_RANGE = Duration.ofHours(24);

    /** 이 서버(WAS)의 hostname. 앱이 켜질 때 한 번만 구한다. */
    private static final String HOSTNAME = resolveHostname();

    private final RegionRepository regionRepository;
    private final MeasurementRunRepository runRepository;
    private final MeasurementResultRepository resultRepository;
    private final LatencyProber latencyProber;

    /**
     * 사용 중인 모든 리전을 동시에 측정하고 결과를 저장한다.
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

        MeasurementRun run = new MeasurementRun(triggerType, HOSTNAME, startedAt, finishedAt);
        for (int i = 0; i < regions.size(); i++) {
            ProbeResult probe = probes.get(i);
            run.addResult(regions.get(i), probe.tcpMs(), probe.latencyMs(), probe.status());
        }
        runRepository.save(run); // cascade 로 결과들도 함께, 하나의 트랜잭션으로 저장된다

        log.info("측정 완료: trigger={}, regions={}, took={}ms",
                triggerType, regions.size(), Duration.between(startedAt, finishedAt).toMillis());
        return MeasurementRunResponse.of(run, run.getResults());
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

    /** 가장 최근 측정 실행 1건의 결과 (3단계에서 Redis 캐시를 앞에 붙일 예정) */
    @Transactional(readOnly = true)
    public MeasurementRunResponse getLatest() {
        MeasurementRun run = runRepository.findTopByOrderByStartedAtDesc()
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "아직 측정 기록이 없습니다."));

        List<MeasurementResult> results = resultRepository.findAllWithRegionByRunId(run.getId());
        return MeasurementRunResponse.of(run, results);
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

    private static String resolveHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
