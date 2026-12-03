package com.example.latencychecker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 앱 전체가 정상적으로 뜨는지 확인한다. (MySQL, Redis 가 떠 있어야 한다: docker compose up -d)
 * 테스트 도중 자동 측정이 실제로 돌지 않도록 스케줄러는 끈다.
 */
@SpringBootTest(properties = "measurement.scheduler.enabled=false")
class LatencyCheckerApplicationTests {

	@Test
	void contextLoads() {
	}

}
