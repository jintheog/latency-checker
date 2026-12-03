package com.example.latencychecker.domain.measurement.entity;

import com.example.latencychecker.domain.region.entity.Region;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 한 번의 실행(run) 안에서 리전 하나를 측정한 결과.
 * 직접 만들지 않고 MeasurementRun.addResult() 로만 만든다.
 */
@Entity
@Table(name = "measurement_results")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeasurementResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** LAZY: 결과를 조회할 때 run 은 실제로 필요할 때만 DB 에서 가져온다. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private MeasurementRun run;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "region_id", nullable = false)
    private Region region;

    /** TCP 연결 시간 평균(ms). 실패했으면 null. 리전 비교·정렬 기준 */
    @Column(name = "tcp_ms")
    private Double tcpMs;

    /** HTTP 응답 시간 평균(ms). 실패했으면 null. 서버 처리 시간이 포함된 참고값 */
    @Column(name = "latency_ms")
    private Double latencyMs;

    /** HTTP 측정 결과 상태 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MeasurementStatus status;

    MeasurementResult(MeasurementRun run, Region region, Double tcpMs, Double latencyMs, MeasurementStatus status) {
        this.run = run;
        this.region = region;
        this.tcpMs = tcpMs;
        this.latencyMs = latencyMs;
        this.status = status;
    }
}
