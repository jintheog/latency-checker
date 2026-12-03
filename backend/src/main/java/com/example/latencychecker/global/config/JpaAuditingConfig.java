package com.example.latencychecker.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * BaseTimeEntity 의 @CreatedDate / @LastModifiedDate 가 동작하도록 켜 주는 설정.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
