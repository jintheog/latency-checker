package com.example.latencychecker.domain.measurement.service;

import com.example.latencychecker.domain.measurement.entity.MeasurementStatus;
import com.example.latencychecker.global.config.HttpClientConfig;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LatencyProber 단위 테스트.
 * Spring 이나 DB 없이, JDK 에 들어 있는 작은 HTTP 서버를 내 PC(localhost)에 띄워서 확인한다.
 */
class LatencyProberTest {

    private final LatencyProber prober = new LatencyProber(new HttpClientConfig().latencyHttpClient());
    private final AtomicInteger requestCount = new AtomicInteger();
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); // 0 = 빈 포트 아무거나

        // 바로 응답하는 주소. 상태 코드는 일부러 403 — 403 이어도 OK 로 처리되는지 확인
        server.createContext("/fast", exchange -> {
            requestCount.incrementAndGet();
            exchange.sendResponseHeaders(403, -1);
            exchange.close();
        });

        // 6초 동안 응답하지 않는 주소 → 5초 타임아웃에 걸려야 한다
        server.createContext("/slow", exchange -> {
            try {
                Thread.sleep(6_000);
            } catch (InterruptedException ignored) {
            }
            exchange.close();
        });

        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void 응답이_오면_OK_이고_워밍업1회_측정3회_총4번_요청한다() {
        ProbeResult result = prober.probe(baseUrl() + "/fast");

        assertThat(result.status()).isEqualTo(MeasurementStatus.OK);
        assertThat(result.latencyMs()).isNotNull().isGreaterThanOrEqualTo(0.0);
        assertThat(requestCount.get()).isEqualTo(4);
    }

    @Test
    void 응답이_5초_넘게_안_오면_TIMEOUT() {
        ProbeResult result = prober.probe(baseUrl() + "/slow");

        assertThat(result.status()).isEqualTo(MeasurementStatus.TIMEOUT);
        assertThat(result.latencyMs()).isNull();
    }

    @Test
    void 연결할_수_없으면_ERROR() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort(); // 잠깐 열었다 닫은 포트 → 아무도 듣고 있지 않음
        }

        ProbeResult result = prober.probe("http://127.0.0.1:" + closedPort);

        assertThat(result.status()).isEqualTo(MeasurementStatus.ERROR);
        assertThat(result.latencyMs()).isNull();
    }

    @Test
    void 주소_형식이_잘못되면_ERROR() {
        assertThat(prober.probe("not a url").status()).isEqualTo(MeasurementStatus.ERROR);
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }
}
