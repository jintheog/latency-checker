package com.example.latencychecker.global.common;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Redis 로 만든 "먼저 잡은 서버만 통과" 장치. 쿨다운과 스케줄러 락에 함께 쓴다.
 *
 * 핵심 명령: SET key value NX EX ttl
 *   - NX: 키가 "없을 때만" 저장한다. 이미 있으면 아무것도 하지 않고 실패를 돌려준다.
 *   - EX: ttl 이 지나면 Redis 가 키를 자동으로 지운다. (서버가 죽어도 락이 영원히 남지 않는다)
 *
 * 확인(키가 있나?)과 저장(키를 넣는다)이 Redis 안에서 명령 하나로 한 번에 일어나므로,
 * WAS 2대가 같은 순간에 시도해도 성공하는 쪽은 반드시 한 대뿐이다.
 *
 * 이 클래스는 락을 "풀지(삭제하지)" 않는다. 쿨다운과 스케줄러 락 모두 ttl 동안 쥐고 있는 게 목적이기 때문이다.
 */
@Component
@RequiredArgsConstructor
public class RedisLock {

    private final StringRedisTemplate redisTemplate;

    /**
     * @return 이번에 잡았으면 true, 이미 다른 누군가가 잡고 있으면 false
     */
    public boolean tryAcquire(String key, Duration ttl) {
        // 값에는 잡은 서버의 hostname 을 넣어 둔다 → 로그로 "누가 잡고 있는지" 확인할 수 있다
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, ServerInfo.hostname(), ttl);
        return Boolean.TRUE.equals(acquired);
    }

    /** 락이 풀리기까지 남은 시간. 락이 없으면 0 */
    public Duration remaining(String key) {
        Long millis = redisTemplate.getExpire(key, TimeUnit.MILLISECONDS);
        return (millis == null || millis < 0) ? Duration.ZERO : Duration.ofMillis(millis);
    }

    /** 지금 락을 쥐고 있는 서버의 hostname */
    public Optional<String> owner(String key) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key));
    }
}
