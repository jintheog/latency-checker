package com.example.latencychecker.domain.region.entity;

import com.example.latencychecker.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 측정 대상 리전 하나 (예: AWS ap-northeast-2 Seoul).
 * 데이터는 Flyway 시드(db/migration/R__seed_regions.sql)로 들어가므로, 애플리케이션 코드에서 새로 만들거나 수정하지 않는다.
 */
@Entity
@Table(
        name = "regions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_regions_provider_code",
                columnNames = {"provider", "code"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA 가 객체를 만들 때 쓰는 기본 생성자
public class Region extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Provider provider;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "endpoint_url", length = 500)
    private String endpointUrl;

    @Column(nullable = false)
    private boolean enabled;
}
