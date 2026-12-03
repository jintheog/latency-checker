-- V1: 처음 테이블 구조 (Flyway 버전 마이그레이션)
--
-- Flyway 가 DB 의 flyway_schema_history 테이블에 "V1 적용 완료"를 기록하고, 다시는 실행하지 않는다.
-- 그래서 이 파일은 한 번 적용된 뒤에는 절대 고치지 않는다. (고치면 체크섬이 달라져 앱이 시작되지 않음)
-- 테이블을 바꿀 일이 생기면 V2__설명.sql 처럼 새 파일을 만든다. 예: ALTER TABLE ... ADD COLUMN ...
--
-- 참고: Flyway 도입 전부터 있던 로컬 DB 는 이 파일을 실행하지 않고 "V1 까지 적용됨"(BASELINE)으로
-- 한 번 표시해 두었다. 그 DB 는 이미 이 구조와 똑같았기 때문이다. 새 DB 는 이 파일부터 실행된다.

CREATE TABLE regions (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    provider     VARCHAR(20)  NOT NULL,              -- AWS / GCP / AZURE / ZADARA
    code         VARCHAR(50)  NOT NULL,              -- 예: ap-northeast-2
    name         VARCHAR(100) NOT NULL,              -- 예: Seoul
    endpoint_url VARCHAR(500) NULL,                  -- 측정할 주소 (미정이면 NULL)
    enabled      BOOLEAN      NOT NULL DEFAULT TRUE, -- false 면 측정/목록에서 제외
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    -- 같은 클라우드에 같은 리전 코드는 한 줄만 존재할 수 있다 (시드 중복 방지)
    CONSTRAINT uk_regions_provider_code UNIQUE (provider, code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 측정 1회 실행 기록. "버튼 한 번" 또는 "스케줄러 1회"가 한 줄이다.
CREATE TABLE measurement_runs (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    trigger_type VARCHAR(20)  NOT NULL,              -- MANUAL / SCHEDULED
    measured_by  VARCHAR(255) NOT NULL,              -- 측정한 WAS 의 hostname
    started_at   DATETIME(6)  NOT NULL,              -- UTC (앱 전체에서 DB 시각은 UTC 로 저장)
    finished_at  DATETIME(6)  NOT NULL,              -- UTC
    PRIMARY KEY (id),
    -- "가장 최근 실행", "기간별 이력" 조회를 빠르게 하기 위한 인덱스
    INDEX idx_measurement_runs_started_at (started_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 실행 1회 안에서 리전 하나의 측정 결과. (실행 1 : 결과 N)
CREATE TABLE measurement_results (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    run_id     BIGINT      NOT NULL,
    region_id  BIGINT      NOT NULL,
    tcp_ms     DOUBLE      NULL,                     -- TCP 연결 시간 3회 평균(ms). 실패하면 NULL (정렬 기준)
    latency_ms DOUBLE      NULL,                     -- HTTP 응답 시간 3회 평균(ms). 실패하면 NULL
    status     VARCHAR(20) NOT NULL,                 -- OK / TIMEOUT / ERROR
    PRIMARY KEY (id),
    -- 리전별 이력 조회(WHERE region_id = ?)용 인덱스
    INDEX idx_measurement_results_region_run (region_id, run_id),
    CONSTRAINT fk_measurement_results_run    FOREIGN KEY (run_id)    REFERENCES measurement_runs (id),
    CONSTRAINT fk_measurement_results_region FOREIGN KEY (region_id) REFERENCES regions (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
