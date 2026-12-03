/**
 * 백엔드 API 응답의 "모양"을 TypeScript 로 적어 둔 파일.
 * Java 의 record(DTO)와 1:1 로 대응한다. 실제 코드는 없고, 오타·누락을 컴파일 단계에서 잡기 위한 용도다.
 *
 * 참고: TypeScript 의 `type A = "X" | "Y"` 는 Java 의 enum 처럼 "이 값들 중 하나만 가능"이라는 뜻이다.
 *       `number | null` 은 "숫자 또는 null" (Java 의 Double 처럼 비어 있을 수 있음).
 */

/** Provider.java */
export type Provider = "AWS" | "GCP" | "AZURE" | "ZADARA";

/** MeasurementStatus.java */
export type MeasurementStatus = "OK" | "TIMEOUT" | "ERROR";

/** TriggerType.java */
export type TriggerType = "MANUAL" | "SCHEDULED";

/** RegionResponse.java — GET /api/regions */
export type Region = {
  id: number;
  provider: Provider;
  code: string;
  name: string;
  endpointUrl: string;
};

/** MeasurementResultResponse.java — 결과 표의 한 줄 */
export type MeasurementResult = {
  regionId: number;
  provider: Provider;
  code: string;
  name: string;
  tcpMs: number | null;
  latencyMs: number | null;
  status: MeasurementStatus;
};

/** MeasurementRunResponse.java — POST /api/measurements, GET /api/measurements/latest */
export type MeasurementRun = {
  runId: number;
  triggerType: TriggerType;
  measuredBy: string;
  /** 서버(한국 시간) 기준 "2026-12-03T10:00:00" 형식. 시간대 표시는 없다. */
  startedAt: string;
  finishedAt: string;
  /** 이미 TCP 빠른 순으로 정렬되어 온다 */
  results: MeasurementResult[];
};

/** MeasurementHistoryResponse.java — 이력 그래프의 점 하나 */
export type HistoryPoint = {
  runId: number;
  measuredAt: string;
  tcpMs: number | null;
  latencyMs: number | null;
  status: MeasurementStatus;
  triggerType: TriggerType;
  measuredBy: string;
};
