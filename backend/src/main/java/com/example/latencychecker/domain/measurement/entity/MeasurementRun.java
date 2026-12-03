package com.example.latencychecker.domain.measurement.entity;

import com.example.latencychecker.domain.region.entity.Region;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 측정 1회 실행. 이 실행 안에 리전별 결과(MeasurementResult)가 여러 개 들어 있다.
 */
@Entity
@Table(name = "measurement_runs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeasurementRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 20)
    private TriggerType triggerType;

    @Column(name = "measured_by", nullable = false)
    private String measuredBy;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "finished_at", nullable = false)
    private LocalDateTime finishedAt;

    /**
     * cascade = ALL: 실행(run)을 저장하면 안에 담긴 결과들도 함께 저장된다.
     * 그래서 save(run) 한 번이 "실행 + 결과 전부"를 하나의 트랜잭션으로 저장한다.
     */
    @OneToMany(mappedBy = "run", cascade = CascadeType.ALL)
    private List<MeasurementResult> results = new ArrayList<>();

    public MeasurementRun(TriggerType triggerType, String measuredBy,
                          LocalDateTime startedAt, LocalDateTime finishedAt) {
        this.triggerType = triggerType;
        this.measuredBy = measuredBy;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }

    /** 리전 하나의 결과를 이 실행에 추가한다. (양쪽 연결을 한 곳에서 맞춰 준다) */
    public void addResult(Region region, Double tcpMs, Double latencyMs, MeasurementStatus status) {
        results.add(new MeasurementResult(this, region, tcpMs, latencyMs, status));
    }
}
