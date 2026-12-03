package com.example.latencychecker.domain.measurement.repository;

import com.example.latencychecker.domain.measurement.entity.MeasurementResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 메서드 이름만으로 표현하기 어려운 조회는 @Query 로 JPQL 을 직접 쓴다.
 * JPQL 은 SQL 과 비슷하지만 테이블이 아니라 엔티티(클래스)와 필드 이름을 쓴다.
 */
public interface MeasurementResultRepository extends JpaRepository<MeasurementResult, Long> {

    /**
     * 특정 실행의 결과 전부 + 각 결과의 리전 정보.
     * "join fetch" 는 리전을 같은 쿼리로 한 번에 가져온다.
     * (안 쓰면 결과 N개마다 리전 조회 쿼리가 한 번씩 더 나가는 "N+1 문제"가 생긴다)
     */
    @Query("""
            select r from MeasurementResult r
            join fetch r.region
            where r.run.id = :runId
            """)
    List<MeasurementResult> findAllWithRegionByRunId(@Param("runId") Long runId);

    /**
     * 리전 하나의 기간별 이력. 측정 시각(실행 시작 시각) 오래된 순.
     */
    @Query("""
            select r from MeasurementResult r
            join fetch r.run run
            where r.region.id = :regionId
              and run.startedAt >= :from
              and run.startedAt < :to
            order by run.startedAt asc
            """)
    List<MeasurementResult> findHistory(@Param("regionId") Long regionId,
                                        @Param("from") LocalDateTime from,
                                        @Param("to") LocalDateTime to);
}
