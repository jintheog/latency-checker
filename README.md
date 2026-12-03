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

- **즉시 측정**: 버튼 한 번으로 모든 리전을 동시에 측정하고, 빠른 순으로 정렬해 표시
- **클라우드별 필터**: AWS / GCP / Azure / Zadara 별로 결과 보기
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

- `java.net.http.HttpClient`로 각 리전 엔드포인트에 **HTTP HEAD** 요청 (타임아웃 5초)
- DNS 조회·TLS 연결 영향을 줄이기 위해 **워밍업 1회 후 3회 측정한 평균값** 사용
- Java 21 **가상 스레드**로 모든 리전을 동시에 측정
- ICMP ping은 클라우드 방화벽에서 막히는 경우가 많아 사용하지 않음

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

---

## 데이터 모델

| 테이블 | 주요 컬럼 |
|---|---|
| `regions` | provider, code, name, endpoint_url, enabled |
| `measurement_runs` | trigger_type (MANUAL / SCHEDULED), measured_by (서버 hostname), started_at, finished_at |
| `measurement_results` | run_id, region_id, latency_ms, status (OK / TIMEOUT / ERROR) |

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

> 구현 후 작성 예정

## 배포

> 구현 후 작성 예정

---

## 로드맵

- [ ] Backend: region 도메인 + 시드 데이터
- [ ] Backend: 측정 로직 + measurement API
- [ ] Redis: 쿨다운, 결과 캐시, 스케줄러 락
- [ ] Frontend: 메인 화면, 이력 그래프
- [ ] Docker Compose (로컬 / 서버별)
- [ ] Zadara 3-tier 배포
- [ ] CI/CD (GitHub Actions)
- [ ] (추가 기능) 사용자 브라우저 기준 측정
