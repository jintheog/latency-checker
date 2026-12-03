/**
 * 시간 변환 도우미.
 *
 * 백엔드는 LocalDateTime(시간대 없음)을 한국 시간 기준으로 주고받는다. 예: "2026-12-03T10:00:00"
 * 브라우저는 사용자 PC 의 시간대를 쓰므로, 해외에서 접속해도 어긋나지 않게 항상 "Asia/Seoul" 로 명시해서 변환한다.
 */

const SEOUL = "Asia/Seoul";

/** 서버 문자열 "2026-12-03T10:00:00" → 밀리초 타임스탬프 (그래프 x축에 사용) */
export function parseServerTime(value: string): number {
  // 서버는 "18:02:39.7812036" 처럼 소수점 7자리까지 줄 수 있다.
  // JavaScript Date 는 밀리초(3자리)까지만 확실히 읽으므로 나머지는 잘라 낸다.
  const trimmed = value.replace(/(\.\d{3})\d+$/, "$1");
  return new Date(`${trimmed}+09:00`).getTime();
}

/** Date → 서버로 보낼 "2026-12-03T10:00:00" (한국 시간) */
export function toServerTime(date: Date): string {
  // "sv-SE"(스웨덴) 로케일은 "2026-12-03 10:00:00" 처럼 ISO 와 거의 같은 형식을 준다 → 공백만 T 로 바꾼다
  return date.toLocaleString("sv-SE", { timeZone: SEOUL, hour12: false }).replace(" ", "T");
}

/** 화면 표시용 "12. 3. 10:00" */
export function formatDateTime(timestamp: number): string {
  return new Date(timestamp).toLocaleString("ko-KR", {
    timeZone: SEOUL,
    month: "numeric",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  });
}

/** 화면 표시용 "18:05:12" (마지막 갱신 시각) */
export function formatClock(date: Date): string {
  // ko-KR 은 "18시 18분 33초"로 길게 나와서, "18:18:33" 을 주는 sv-SE 형식을 쓴다
  return date.toLocaleTimeString("sv-SE", { timeZone: SEOUL });
}

/** 숫자 ms 를 "12.3 ms" 로. null 이면 "—" (측정 실패) */
export function formatMs(value: number | null): string {
  return value == null ? "—" : `${value.toFixed(1)} ms`;
}
