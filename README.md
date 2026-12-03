# Cloud Region Latency Checker

Zadara 한국 리전에 배포한 서버에서 **AWS · GCP · Azure · Zadara** 각 리전까지의 네트워크 지연 시간(latency)을 주기적으로 측정하고 기록하는 웹 애플리케이션입니다.

> 🚧 개발 중 — 아래 내용 중 일부는 구현 예정입니다.

---

## 만든 이유

### 배경
Zadara는 국내 데이터센터 기반의 엣지 클라우드라서, 실제 고객은 AWS·Azure 같은 퍼블릭 클라우드와 함께 쓰는 **하이브리드·멀티클라우드 구성**을 많이 고려할 것으로 보았습니다.
예를 들어 "주 시스템은 Zadara 한국, DR은 AWS 도쿄"처럼 구성하면, 두 리전 사이의 지연 시간이 DB 복제 방식(동기/비동기)이나 서비스 간 API 호출 성능에 직접 영향을 줍니다.

### 문제
기존 latency 측정 도구는 대부분
1. **클라우드 하나만** 측정하고,
2. **사용자 브라우저 위치**에서 측정하며,
3. **한 번만** 측정합니다.

그래서 "Zadara 한국 데이터센터에서 각 퍼블릭 클라우드 리전까지 **평소에** 얼마나 걸리는가"라는 질문에는 답하기 어렵습니다.

### 해결
Zadara 한국 리전에 배포한 서버에서 주요 클라우드 리전까지의 latency를 **10분마다 측정해 기록**합니다.
하이브리드 구성을 제안하거나 DR 리전을 고를 때, 감이 아니라 **실측 데이터**를 근거로 활용할 수 있습니다.

---

## 주요 기능

- **즉시 측정**: 버튼 한 번으로 모든 리전을 동시에 측정하고, TCP 연결 시간이 빠른 순으로 정렬해 표시 (HTTP 응답 시간도 함께 표시. 화면에서 "HTTP 순"으로 바꿔 볼 수 있음)
- **클라우드별 필터**: AWS / GCP / Azure / Zadara 별로 결과 보기 (측정 중인 리전이 없는 클라우드는 버튼을 숨김)
- **자동 갱신**: 화면이 1분마다 최근 측정 결과를 확인해, 새 측정이 있으면 표와 그래프를 다시 그림
- **자동 측정**: 10분마다 백그라운드에서 측정해 이력 저장
- **이력 그래프**: 리전별 시간대에 따른 latency 변화 확인
- **남용 방지**: 로그인이 없는 대신, 수동 측정에 30초 쿨다운 적용

---

## 아키텍처

3-tier 구조로 Zadara zCompute에 배포합니다.

```
            [ 사용자 ]
                │
     ┌──────────▼──────────┐
     │  External LB        │
     └──────┬───────┬──────┘
   WEB  ┌───▼──┐ ┌──▼───┐   Nginx + Next.js (정적 빌드)
        │web-1 │ │web-2 │   /api 요청은 Internal LB로 프록시
        └───┬──┘ └──┬───┘
     ┌──────▼───────▼──────┐
     │  Internal LB        │
     └──────┬───────┬──────┘
   WAS  ┌───▼──┐ ┌──▼───┐   Spring Boot
        │was-1 │ │was-2 │ ──── NAT Gateway ──▶ AWS / GCP / Azure / Zadara 엔드포인트
        └───┬──┘ └──┬───┘
     ┌──────▼───────▼──────┐
   DB│  MySQL + Redis      │
     └─────────────────────┘
```

- WAS는 각 클라우드로 직접 요청을 보내야 하므로, private 서브넷에 **NAT Gateway**가 필요합니다.
- WAS가 2대이므로 자동 측정 스케줄러가 중복 실행되지 않도록 **Redis 분산 락**을 사용합니다.

---

## 기술 스택

| 구분 | 기술 |
|---|---|
| Frontend | Next.js (React, TypeScript), static export |
| Backend | Java 21, Spring Boot 4.0, Spring Data JPA, Gradle |
| Database | MySQL 8 |
| Cache / Lock | Redis |
| Web Server | Nginx |
| Infra | Zadara zCompute (VPC, Load Balancer, NAT Gateway) |
| Deploy | Docker, Docker Compose, GitHub Actions (예정) |

---

## 측정 방식

리전마다 두 가지 값을 차례로 잽니다. 둘 다 **워밍업 1회 후 3회 측정한 평균값**이고, 타임아웃은 5초입니다.

| 값 | 측정 방법 | 의미 |
|---|---|---|
| **TCP 연결 시간** (`tcp_ms`) | `java.net.Socket`으로 TCP 연결(3-way handshake)만 맺고 바로 닫음. DNS 조회는 미리 따로 해서 제외 | 순수 네트워크 왕복 시간에 가까움 → **리전 간 비교·정렬 기준** |
| **HTTP 응답 시간** (`latency_ms`) | `java.net.http.HttpClient`로 **HTTP HEAD** 요청. 워밍업으로 맺은 연결을 재사용해 DNS·TLS 시간은 제외 | 네트워크 왕복 + **서버 처리 시간** |

- 엔드포인트마다 서버 처리 시간이 다르기 때문에(예: DynamoDB vs EC2 API), HTTP 값만으로는 네트워크 거리를 공정하게 비교할 수 없습니다. 그래서 정렬은 TCP 기준으로 하고, HTTP 값은 참고용으로 함께 보여 줍니다. TCP 측정에 실패한 리전은 맨 뒤에 둡니다.
- `status`(OK / TIMEOUT / ERROR)는 HTTP 결과 기준입니다. TCP는 성공했는데 HTTP가 실패하면 "네트워크는 정상, 서버 응답이 문제"로 볼 수 있습니다.
- Java 21 **가상 스레드**로 모든 리전을 동시에 측정
- ICMP ping은 클라우드 방화벽에서 막히는 경우가 많아 사용하지 않음

### 엔드포인트 선정 기준

- 해당 리전에 실제로 있는 **리전 고유 주소**만 사용합니다. (예: `dynamodb.ap-northeast-2.amazonaws.com`)
- **CDN, Anycast, 글로벌 엔드포인트**처럼 사용자와 가까운 거점에서 연결을 받는 주소는 쓰지 않습니다.
  이런 주소는 TCP 연결이 해당 리전이 아니라 가까운 거점에서 끝나서, 값이 실제보다 낮게 나옵니다.
- 새 엔드포인트를 추가하면 다른 리전과 비교해 값이 거리에 맞는지 확인합니다. (예: 미국 리전인데 10ms 이하면 의심)

### 측정 대상 예시

| Provider | 엔드포인트 형식 |
|---|---|
| AWS | `https://dynamodb.<region>.amazonaws.com` |
| Zadara | `https://compute-iaas-kr1-01.zadara.com/api/v2/aws/ec2/` |
| GCP | 확인 중 |
| Azure | 확인 중 |

---

## API

| Method | URL | 설명 |
|---|---|---|
| GET | `/api/regions?provider=` | 리전 목록 |
| POST | `/api/measurements` | 즉시 측정 (쿨다운 중이면 `429`) |
| GET | `/api/measurements/latest` | 최근 측정 결과 (Redis 캐시) |
| GET | `/api/measurements/history?regionId=&from=&to=` | 리전별 측정 이력 |

**시각 형식**: API의 모든 시각은 시간대가 붙은 ISO-8601이고, 응답은 UTC(`2026-12-03T09:00:00Z`)로 내려갑니다. 요청의 `from`/`to`도 `Z`나 `+09:00` 같은 시간대가 있어야 하며, 없으면 `400`입니다. DB에도 UTC로 저장하고, 한국 시간 변환은 화면에서만 합니다. 그래서 서버나 컨테이너의 시간대 설정과 상관없이 같은 결과가 나옵니다.

---

## 데이터 모델

| 테이블 | 주요 컬럼 |
|---|---|
| `regions` | provider, code, name, endpoint_url, enabled |
| `measurement_runs` | trigger_type (MANUAL / SCHEDULED), measured_by (서버 hostname), started_at, finished_at |
| `measurement_results` | run_id, region_id, tcp_ms (TCP 연결 시간), latency_ms (HTTP 응답 시간), status (OK / TIMEOUT / ERROR) |

`measured_by`에는 측정한 WAS의 hostname을 저장해, 로드밸런서가 요청을 두 서버에 나눠 보내는지도 확인할 수 있습니다.

---

## 프로젝트 구조 (Backend)

```
com.example.latencychecker
├── domain
│   ├── region          # 리전·엔드포인트 목록
│   └── measurement     # 측정 실행·결과·이력
└── global
    ├── config          # HttpClient, Redis, CORS, Scheduling
    ├── exception       # 공통 예외 처리
    └── common          # BaseTimeEntity
```

---

## 로컬 실행

```powershell
Copy-Item .env.example .env        # 값 채우기

# A) 개발: MySQL·Redis 만 컨테이너로, 백엔드·프론트는 직접 실행
docker compose up -d
cd backend;  .\gradlew bootRun     # http://localhost:8080
cd frontend; npm run dev           # http://localhost:3000

# B) 배포 모습 확인: web 1대 + was 2대 + MySQL + Redis 전부 컨테이너로
docker compose --profile app up -d --build   # http://localhost:8000
```

## 배포

서버마다 `deploy/` 아래의 compose 파일 하나씩을 씁니다. 각 폴더에서 `.env.example`을 `.env`로 복사해 값을 채운 뒤 `docker compose up -d --build`로 실행합니다.

| 서버 | 폴더 | 띄우는 것 | 열 포트 (보안 그룹) |
|---|---|---|---|
| web-1, web-2 | `deploy/web` | Nginx + 정적 빌드. `/api`는 `API_UPSTREAM`(Internal LB)으로 프록시 | 80 ← External LB |
| was-1, was-2 | `deploy/was` | Spring Boot. 서버마다 `WAS_HOSTNAME`만 다르게 | 8080 ← Internal LB |
| db | `deploy/db` | MySQL + Redis | 3306, 6379 ← WAS |

---

## 로드맵

- [x] Backend: region 도메인 + 시드 데이터
- [x] Backend: 측정 로직 + measurement API
- [x] Redis: 쿨다운, 결과 캐시, 스케줄러 락
- [x] Frontend: 메인 화면, 이력 그래프
- [ ] GCP·Azure 엔드포인트 확보 — 현재 보류. 리전 고유 주소를 정하기 전까지 `R__seed_regions.sql`에서 `enabled = FALSE`로 두고, 화면 필터에서도 숨김
- [x] Docker Compose (로컬 / 서버별)
- [x] DB 마이그레이션 도구(Flyway) 도입 — **배포 전 필수**. 테이블 변경은 `db/migration/V{번호}__설명.sql` 새 파일로 추가 (적용된 V 파일은 수정 금지), 리전 시드는 `R__seed_regions.sql`
- [ ] Zadara 3-tier 배포
- [ ] CI/CD (GitHub Actions)
- [ ] (추가 기능) 사용자 브라우저 기준 측정
