package com.example.latencychecker.global.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 Redis(docker compose)에 붙어서 RedisLock 이 "한 명만 통과"를 지키는지 확인한다.
 * 다른 데이터와 섞이지 않도록 테스트 전용 키를 쓰고, 끝나면 지운다.
 */
@SpringBootTest(properties = "measurement.scheduler.enabled=false")
class RedisLockTest {

    private static final String KEY = "latency:test:redis-lock";

    @Autowired
    private RedisLock redisLock;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @AfterEach
    void cleanUp() {
        redisTemplate.delete(KEY);
    }

    @Test
    void 처음엔_잡히고_두번째는_실패하며_남은시간과_주인을_알려준다() {
        assertThat(redisLock.tryAcquire(KEY, Duration.ofSeconds(30))).isTrue();
        assertThat(redisLock.tryAcquire(KEY, Duration.ofSeconds(30))).isFalse();

        assertThat(redisLock.remaining(KEY)).isPositive().isLessThanOrEqualTo(Duration.ofSeconds(30));
        assertThat(redisLock.owner(KEY)).contains(ServerInfo.hostname());
    }

    @Test
    void ttl이_지나면_다시_잡을_수_있다() throws InterruptedException {
        assertThat(redisLock.tryAcquire(KEY, Duration.ofMillis(300))).isTrue();
        Thread.sleep(500);

        assertThat(redisLock.tryAcquire(KEY, Duration.ofSeconds(30))).isTrue();
    }

    @Test
    void 동시에_20번_시도해도_딱_한번만_성공한다() throws Exception {
        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            tasks.add(() -> redisLock.tryAcquire(KEY, Duration.ofSeconds(30)));
        }

        int successCount = 0;
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<Boolean> future : executor.invokeAll(tasks)) {
                if (future.get()) {
                    successCount++;
                }
            }
        }

        assertThat(successCount).isEqualTo(1);
    }
}
