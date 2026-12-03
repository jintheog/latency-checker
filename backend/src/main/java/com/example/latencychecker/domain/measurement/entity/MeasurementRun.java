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

import java.time.Instant;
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

    /*
     * 시각은 LocalDateTime 이 아니라 Instant 로 다룬다.
     * - LocalDateTime: "18:00" 같은 벽시계 값만 있고 어느 나라 시각인지 모른다.
     *   LocalDateTime.now() 는 서버의 시간대를 따르므로, UTC 서버에서는 한국 18:00 이 "09:00" 으로 기록된다.
     * - Instant: 세계 공통의 "한 순간". 서버 시간대와 상관없이 같은 값이다.
     * DB 에는 UTC 로 저장하고(application.yml 의 hibernate.jdbc.time_zone), 한국 시간 표시는 화면에서 한다.
     */
    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at", nullable = false)
    private Instant finishedAt;

    /**
     * cascade = ALL: 실행(run)을 저장하면 안에 담긴 결과들도 함께 저장된다.
     * 그래서 save(run) 한 번이 "실행 + 결과 전부"를 하나의 트랜잭션으로 저장한다.
     */
    @OneToMany(mappedBy = "run", cascade = CascadeType.ALL)
    private List<MeasurementResult> results = new ArrayList<>();

    public MeasurementRun(TriggerType triggerType, String measuredBy,
                          Instant startedAt, Instant finishedAt) {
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
