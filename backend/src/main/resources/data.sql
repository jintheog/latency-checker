-- 리전 시드 데이터. 앱이 시작될 때마다 실행된다.
--
-- 중복 방지 방법: INSERT ... ON DUPLICATE KEY UPDATE (upsert)
--   - (provider, code) 가 이미 있으면 INSERT 대신 UPDATE 를 한다.
--   - 서버를 재시작해도, WAS 2대가 동시에 실행해도 행이 늘어나지 않는다.
--     (판단 기준은 DB 의 UNIQUE 제약이므로 동시에 실행돼도 DB 가 막아 준다)
--   - 이 파일에서 이름/주소/enabled 를 고치고 재시작하면 DB 에도 반영된다.

INSERT INTO regions (provider, code, name, endpoint_url, enabled)
VALUES
    -- AWS: DynamoDB 리전 엔드포인트
    ('AWS', 'ap-northeast-2', 'Seoul',     'https://dynamodb.ap-northeast-2.amazonaws.com', TRUE),
    ('AWS', 'ap-northeast-1', 'Tokyo',     'https://dynamodb.ap-northeast-1.amazonaws.com', TRUE),
    ('AWS', 'ap-northeast-3', 'Osaka',     'https://dynamodb.ap-northeast-3.amazonaws.com', TRUE),
    ('AWS', 'ap-east-1',      'Hong Kong', 'https://dynamodb.ap-east-1.amazonaws.com',      TRUE),
    ('AWS', 'ap-southeast-1', 'Singapore', 'https://dynamodb.ap-southeast-1.amazonaws.com', TRUE),
    ('AWS', 'us-west-2',      'Oregon',    'https://dynamodb.us-west-2.amazonaws.com',      TRUE),
    ('AWS', 'us-east-1',      'N. Virginia','https://dynamodb.us-east-1.amazonaws.com',     TRUE),
    ('AWS', 'eu-central-1',   'Frankfurt', 'https://dynamodb.eu-central-1.amazonaws.com',   TRUE),

    -- Zadara: 한국 리전 zCompute API
    ('ZADARA', 'kr1', 'Korea', 'https://compute-iaas-kr1-01.zadara.com/api/v2/aws/ec2/', TRUE),

    -- TODO: GCP 측정 엔드포인트 미정 (README "확인 중"). 주소를 정하면 endpoint_url 을 채우고 enabled 를 TRUE 로.
    ('GCP', 'asia-northeast3', 'Seoul', NULL, FALSE),
    ('GCP', 'asia-northeast1', 'Tokyo', NULL, FALSE),

    -- TODO: Azure 측정 엔드포인트 미정 (README "확인 중"). 주소를 정하면 endpoint_url 을 채우고 enabled 를 TRUE 로.
    ('AZURE', 'koreacentral', 'Korea Central', NULL, FALSE),
    ('AZURE', 'japaneast',    'Japan East',    NULL, FALSE)
AS src
ON DUPLICATE KEY UPDATE
    name         = src.name,
    endpoint_url = src.endpoint_url,
    enabled      = src.enabled;
