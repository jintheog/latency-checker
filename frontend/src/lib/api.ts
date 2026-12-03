import type { HistoryPoint, MeasurementRun, Region } from "./types";

/**
 * 백엔드 API 호출 모음.
 *
 * 모든 주소는 "/api/..." 상대 경로다. (http://localhost:8080 같은 주소를 코드에 적지 않는다)
 *  - 개발: next.config.ts 의 rewrites 가 Spring Boot 로 전달
 *  - 운영: Nginx 가 Internal LB → WAS 로 전달
 * 그래서 같은 코드가 어디에 배포돼도 그대로 동작한다.
 */

/** API 가 2xx 가 아닌 응답을 줬을 때 던지는 에러. Java 의 BusinessException 과 비슷한 역할 */
export class ApiError extends Error {
  status: number;
  /** 429 응답의 Retry-After 헤더 값(초). 없으면 undefined */
  retryAfterSeconds?: number;

  constructor(status: number, message: string, retryAfterSeconds?: number) {
    super(message);
    this.status = status;
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

/**
 * 공통 요청 함수. <T> 는 Java 제네릭과 같은 뜻으로, "응답 JSON 을 T 타입으로 보겠다"는 의미.
 * async / await: 네트워크 응답을 기다리는 동안 화면이 멈추지 않게 하는 문법 (Java 의 CompletableFuture 와 비슷)
 */
async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`/api${path}`, init);

  if (!res.ok) {
    // 백엔드 GlobalExceptionHandler 는 { status, message } 형태로 에러를 준다. 그 message 를 화면에 보여 준다.
    let message = `요청에 실패했습니다 (HTTP ${res.status})`;
    try {
      const body = await res.json();
      if (body?.message) message = body.message;
    } catch {
      // 본문이 JSON 이 아니면(예: 백엔드가 꺼져 있어 프록시가 에러 페이지를 줌) 기본 메시지를 쓴다
    }
    const retryAfter = res.headers.get("Retry-After");
    throw new ApiError(res.status, message, retryAfter ? Number(retryAfter) : undefined);
  }

  return (await res.json()) as T;
}

/** GET /api/regions — 측정 대상(enabled) 리전 목록 */
export function getRegions(): Promise<Region[]> {
  return request<Region[]>("/regions");
}

/** GET /api/measurements/latest — 최근 측정 결과. 아직 측정 기록이 없으면(404) null */
export async function getLatest(): Promise<MeasurementRun | null> {
  try {
    return await request<MeasurementRun>("/measurements/latest");
  } catch (e) {
    if (e instanceof ApiError && e.status === 404) return null;
    throw e;
  }
}

/** POST /api/measurements — 지금 바로 측정. 쿨다운 중이면 ApiError(status 429, retryAfterSeconds) */
export function measureNow(): Promise<MeasurementRun> {
  return request<MeasurementRun>("/measurements", { method: "POST" });
}

/** GET /api/measurements/history — from/to 는 UTC ISO 문자열 (예: "2026-12-03T00:00:00.000Z") */
export function getHistory(regionId: number, from: string, to: string): Promise<HistoryPoint[]> {
  const params = new URLSearchParams({ regionId: String(regionId), from, to });
  return request<HistoryPoint[]>(`/measurements/history?${params}`);
}
