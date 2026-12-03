/**
 * 시간 변환 도우미.
 *
 * 백엔드는 시각을 시간대가 붙은 ISO-8601(UTC) 문자열로 주고받는다. 예: "2026-12-03T09:00:00Z"
 *  - 끝의 Z 는 "UTC 기준"이라는 뜻이다. → 한국 시간으로는 18:00
 *  - 시간대가 문자열 안에 들어 있으므로, 서버·브라우저의 시간대 설정과 상관없이 항상 같은 순간을 가리킨다.
 *
 * 화면에 보여 줄 때만 한국 시간(Asia/Seoul)으로 바꾼다. 해외에서 접속해도 한국 시간으로 보이게 명시한다.
 */

const SEOUL = "Asia/Seoul";

/** 서버 문자열 "2026-12-03T09:00:00.123456Z" → 밀리초 타임스탬프 (그래프 x축, 화면 표시에 사용) */
export function parseServerTime(value: string): number {
  // 서버는 소수점 아래를 9자리(나노초)까지 줄 수 있다.
  // JavaScript Date 는 밀리초(3자리)까지만 확실히 읽으므로 나머지는 잘라 낸다.
  const trimmed = value.replace(/(\.\d{3})\d+/, "$1");
  return new Date(trimmed).getTime();
}

/** Date → 서버로 보낼 "2026-12-03T09:00:00.000Z" (UTC) */
export function toServerTime(date: Date): string {
  return date.toISOString();
}

/** 화면 표시용 "12. 3. 18:00" (한국 시간) */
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

/** 화면 표시용 "18:05:12" (마지막 갱신 시각, 한국 시간) */
export function formatClock(date: Date): string {
  // ko-KR 은 "18시 18분 33초"로 길게 나와서, "18:18:33" 을 주는 sv-SE 형식을 쓴다
  return date.toLocaleTimeString("sv-SE", { timeZone: SEOUL });
}

/** 숫자 ms 를 "12.3 ms" 로. null 이면 "—" (측정 실패) */
export function formatMs(value: number | null): string {
  return value == null ? "—" : `${value.toFixed(1)} ms`;
}
