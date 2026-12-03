-- 앱이 시작될 때마다 실행된다.
-- IF NOT EXISTS 덕분에 테이블이 이미 있으면 아무것도 하지 않는다.

CREATE TABLE IF NOT EXISTS regions (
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
