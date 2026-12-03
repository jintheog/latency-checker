-- 리전 시드 데이터 (Flyway 반복 마이그레이션: 파일 이름이 R__ 로 시작)
--
-- 언제 실행되나: 버전 마이그레이션(V1, V2 ...)이 끝난 뒤, 이 파일 내용이 바뀌었을 때만 다시 실행된다.
--   - 이 파일에서 이름/주소/enabled 를 고치고 앱을 재시작하면 DB 에도 반영된다.
--   - 내용이 그대로면 재시작해도 실행하지 않는다.
--
-- 중복 방지 방법: INSERT ... ON DUPLICATE KEY UPDATE (upsert)
--   - (provider, code) 가 이미 있으면 INSERT 대신 UPDATE 를 한다. 그래서 다시 실행돼도 행이 늘지 않는다.
--   - WAS 2대가 동시에 시작해도 Flyway 가 DB 락으로 한 대씩 차례로 처리한다.
--   - 리전을 지울 때는 이 파일에서 줄을 빼지 말고 enabled 를 FALSE 로 바꾼다
--     (이미 측정 결과가 그 리전을 가리키고 있어서 DELETE 할 수 없다).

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
