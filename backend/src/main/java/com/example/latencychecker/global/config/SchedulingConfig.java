package com.example.latencychecker.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @Scheduled 가 붙은 메서드가 정해진 시각에 실행되도록 켜 주는 설정.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
