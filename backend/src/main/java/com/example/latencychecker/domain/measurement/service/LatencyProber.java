package com.example.latencychecker.domain.measurement.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

/**
 * 엔드포인트 하나의 latency 를 잰다. (네트워크 요청만 담당, DB 는 모른다)
 *
 * 두 가지 값을 차례로 잰다 (README "측정 방식"):
 *   1) TCP 연결 시간 — TCP 연결(3-way handshake)만 맺고 바로 닫는다. 서버 프로그램이 관여하지 않아
 *      순수 네트워크 왕복 시간에 가깝다. → 리전 비교·정렬 기준
 *   2) HTTP 응답 시간 — HEAD 요청. 네트워크 왕복 + 서버 처리 시간. → 참고용
 * 둘 다 워밍업 1회(결과 버림) 후 3회 평균이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LatencyProber {

    /** 연결 또는 응답을 기다리는 최대 시간 */
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final int WARMUP_COUNT = 1;
    private static final int MEASURE_COUNT = 3;

    private final HttpClient httpClient;

    /**
     * 이 메서드는 예외를 밖으로 던지지 않는다. 실패도 결과(ProbeResult)로 돌려준다.
     * → 리전 하나가 실패해도 나머지 리전 측정에 영향을 주지 않는다.
     */
    public ProbeResult probe(String endpointUrl) {
        URI uri;
        try {
            uri = URI.create(endpointUrl);
        } catch (IllegalArgumentException e) {
            log.warn("잘못된 엔드포인트 주소: {}", endpointUrl);
            return ProbeResult.error(null);
        }

        Double tcpMs = measureTcp(uri);
        return measureHttp(uri, tcpMs);
    }

    // ------------------------------------------------------------------
    // 1) TCP 연결 시간
    // ------------------------------------------------------------------

    /** @return 평균(ms). 실패하면 null */
    private Double measureTcp(URI uri) {
        String host = uri.getHost();
        if (host == null) {
            return null;
        }
        int port = (uri.getPort() != -1) ? uri.getPort()
                : "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;

        try {
            // DNS 조회를 여기서 먼저 한 번만 한다. → 아래 측정 시간에 DNS 조회 시간이 섞이지 않는다.
            InetSocketAddress address = new InetSocketAddress(InetAddress.getByName(host), port);

            for (int i = 0; i < WARMUP_COUNT; i++) {
                connectOnce(address);
            }
            long totalNanos = 0;
            for (int i = 0; i < MEASURE_COUNT; i++) {
                totalNanos += connectOnce(address);
            }
            return averageMs(totalNanos);

        } catch (IOException e) {
            // DNS 실패(UnknownHostException), 연결 타임아웃(SocketTimeoutException), 연결 거부 등
            log.info("TCP 측정 실패: {} ({})", uri, e.toString());
            return null;
        }
    }

    /** TCP 연결을 한 번 맺고 닫는다. 연결에 걸린 시간(ns)만 돌려준다 (닫는 시간은 제외). */
    private long connectOnce(InetSocketAddress address) throws IOException {
        try (Socket socket = new Socket()) {
            long start = System.nanoTime();
            socket.connect(address, (int) TIMEOUT.toMillis());
            return System.nanoTime() - start;
        }
    }

    // ------------------------------------------------------------------
    // 2) HTTP 응답 시간
    // ------------------------------------------------------------------

    private ProbeResult measureHttp(URI uri, Double tcpMs) {
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(uri)
                    .HEAD()
                    .timeout(TIMEOUT)
                    .build();
        } catch (IllegalArgumentException e) {
            log.warn("잘못된 엔드포인트 주소: {}", uri);
            return ProbeResult.error(tcpMs);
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
            return ProbeResult.ok(tcpMs, averageMs(totalNanos));

        } catch (HttpTimeoutException e) {
            // 연결 타임아웃(HttpConnectTimeoutException)도 이 예외의 하위 타입이라 여기서 함께 잡힌다.
            log.info("HTTP 측정 타임아웃: {}", uri);
            return ProbeResult.timeout(tcpMs);
        } catch (IOException e) {
            log.info("HTTP 측정 실패: {} ({})", uri, e.toString());
            return ProbeResult.error(tcpMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // 중단 요청 표시를 되살려 둔다 (Java 관례)
            return ProbeResult.error(tcpMs);
        }
    }

    /** 응답 본문은 필요 없으므로 버린다(discarding). HEAD 라 본문도 없다. */
    private void send(HttpRequest request) throws IOException, InterruptedException {
        httpClient.send(request, HttpResponse.BodyHandlers.discarding());
    }

    /** 3회 합계(ns) → 평균(ms), 소수점 둘째 자리까지 */
    private static double averageMs(long totalNanos) {
        double averageMs = totalNanos / (double) MEASURE_COUNT / 1_000_000;
        return Math.round(averageMs * 100) / 100.0;
    }
}
