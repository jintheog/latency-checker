package com.example.latencychecker.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * 측정에 쓰는 HttpClient 를 하나 만들어 Spring Bean 으로 등록한다.
 *
 * HttpClient 는 한 번 맺은 연결(TCP + TLS)을 재사용한다(keep-alive).
 * 그래서 "워밍업 1회"로 연결을 미리 맺어 두면, 이후 3회 측정에는 DNS 조회·TLS 핸드셰이크 시간이 빠지고
 * 순수한 네트워크 왕복 시간에 가까운 값이 나온다.
 */
@Configuration
public class HttpClientConfig {

    /** 연결 타임아웃. 응답 타임아웃은 요청마다 따로 건다 (LatencyProber). */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    @Bean
    public HttpClient latencyHttpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                // 리다이렉트를 따라가면 다른 서버까지 재게 되므로 따라가지 않는다.
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }
}
