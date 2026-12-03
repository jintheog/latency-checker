package com.example.latencychecker.domain.measurement.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

/**
 * 엔드포인트 하나의 latency 를 잰다. (네트워크 요청만 담당, DB 는 모른다)
 *
 * 방법 (README "측정 방식"):
 *   1) HEAD 요청 1회 — 워밍업. 결과는 버린다. (DNS 조회, TCP/TLS 연결을 여기서 끝낸다)
 *   2) HEAD 요청 3회 — 각각 걸린 시간을 재서 평균을 낸다.
 *   한 번이라도 실패하면 그 리전은 실패(TIMEOUT / ERROR)로 기록한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LatencyProber {

    /** 요청 하나가 응답을 받기까지 기다리는 최대 시간 */
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    private static final int WARMUP_COUNT = 1;
    private static final int MEASURE_COUNT = 3;

    private final HttpClient httpClient;

    /**
     * 이 메서드는 예외를 밖으로 던지지 않는다. 실패도 결과(ProbeResult)로 돌려준다.
     * → 리전 하나가 실패해도 나머지 리전 측정에 영향을 주지 않는다.
     */
    public ProbeResult probe(String endpointUrl) {
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(endpointUrl))
                    .HEAD()
                    .timeout(REQUEST_TIMEOUT)
                    .build();
        } catch (IllegalArgumentException e) {
            log.warn("잘못된 엔드포인트 주소: {}", endpointUrl);
            return ProbeResult.error();
        }

        try {
            for (int i = 0; i < WARMUP_COUNT; i++) {
                send(request);
            }

            long totalNanos = 0;
            for (int i = 0; i < MEASURE_COUNT; i++) {
                long start = System.nanoTime(); // 시간 "간격"을 잴 때는 currentTimeMillis 보다 nanoTime 이 정확하다
                send(request);
                totalNanos += System.nanoTime() - start;
            }

            double averageMs = totalNanos / (double) MEASURE_COUNT / 1_000_000;
            return ProbeResult.ok(Math.round(averageMs * 100) / 100.0); // 소수점 둘째 자리까지

        } catch (HttpTimeoutException e) {
            // 연결 타임아웃(HttpConnectTimeoutException)도 이 예외의 하위 타입이라 여기서 함께 잡힌다.
            log.info("측정 타임아웃: {}", endpointUrl);
            return ProbeResult.timeout();
        } catch (IOException e) {
            log.info("측정 실패: {} ({})", endpointUrl, e.toString());
            return ProbeResult.error();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // 중단 요청 표시를 되살려 둔다 (Java 관례)
            return ProbeResult.error();
        }
    }

    /** 응답 본문은 필요 없으므로 버린다(discarding). HEAD 라 본문도 없다. */
    private void send(HttpRequest request) throws IOException, InterruptedException {
        httpClient.send(request, HttpResponse.BodyHandlers.discarding());
    }
}
