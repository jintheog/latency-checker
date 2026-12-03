"use client";

import { useState } from "react";
import type { MeasurementResult, MeasurementStatus } from "@/lib/types";
import { formatMs } from "@/lib/time";
import { providerLabel } from "./ProviderFilter";

/** 상태는 색만으로 구분하지 않고 아이콘 + 글자를 함께 보여 준다 (색약 사용자 고려) */
const STATUS_TEXT: Record<MeasurementStatus, string> = {
  OK: "✓ 정상",
  TIMEOUT: "⏱ 시간 초과",
  ERROR: "✕ 오류",
};

/** 정렬 기준: TCP 연결 시간(tcpMs) 또는 HTTP 응답 시간(latencyMs) */
type SortKey = "tcp" | "http";

const SORT_OPTIONS: { value: SortKey; label: string }[] = [
  { value: "tcp", label: "TCP 순" },
  { value: "http", label: "HTTP 순" },
];

/**
 * 빠른 순 비교 함수. 값이 없으면(null = 측정 실패) 항상 뒤로 보낸다.
 * Java 의 Comparator.nullsLast(naturalOrder()) 와 같은 역할.
 * 반환값: 음수면 a 가 앞, 양수면 b 가 앞, 0 이면 순서 유지.
 */
function compareNullsLast(a: number | null, b: number | null): number {
  if (a == null && b == null) return 0;
  if (a == null) return 1;
  if (b == null) return -1;
  return a - b;
}

/**
 * 화면용 정렬. API 응답(TCP 순)은 그대로 두고, 복사본을 만들어 다시 정렬한다.
 *  - TCP 순: tcpMs 빠른 순 (서버와 같은 기준)
 *  - HTTP 순: latencyMs 빠른 순, 같으면 tcpMs 빠른 순
 * 어느 기준이든 값이 없는 리전은 맨 뒤.
 */
function sortResults(results: MeasurementResult[], sortKey: SortKey): MeasurementResult[] {
  // [...results] = 배열 복사. sort() 는 원본 배열을 바꿔 버리므로, 부모가 준 데이터를 건드리지 않게 복사본을 정렬한다.
  return [...results].sort((a, b) =>
    sortKey === "tcp"
      ? compareNullsLast(a.tcpMs, b.tcpMs) || compareNullsLast(a.latencyMs, b.latencyMs)
      : compareNullsLast(a.latencyMs, b.latencyMs) || compareNullsLast(a.tcpMs, b.tcpMs),
  );
}

/**
 * 측정 결과 표 + 정렬 기준 전환 버튼.
 * 줄을 누르면 onSelect 로 그 리전 id 를 부모에게 알려서, 아래 이력 그래프가 그 리전으로 바뀐다.
 *
 * 정렬 기준(sortKey)은 이 표에서만 쓰는 화면 상태라 이 컴포넌트가 직접 갖는다.
 * 필터를 바꾸거나 자동 갱신으로 결과가 새로 와도 선택한 정렬 기준은 유지된다.
 */
export default function ResultTable({
  results,
  selectedRegionId,
  onSelect,
}: {
  results: MeasurementResult[];
  selectedRegionId: number | null;
  onSelect: (regionId: number) => void;
}) {
  const [sortKey, setSortKey] = useState<SortKey>("tcp");
  const sorted = sortResults(results, sortKey);

  return (
    <>
      <div className="table-toolbar">
        <div className="filter" role="group" aria-label="정렬 기준">
          {SORT_OPTIONS.map((option) => (
            <button
              key={option.value}
              type="button"
              className={option.value === sortKey ? "chip chip-active" : "chip"}
              aria-pressed={option.value === sortKey}
              onClick={() => setSortKey(option.value)}
            >
              {option.label}
            </button>
          ))}
        </div>
        <p className="muted small legend-text">
          <strong>TCP</strong>: 리전까지의 네트워크 거리 (리전 비교 기준) / <strong>HTTP</strong>: 서버 처리 시간 포함
          (참고값)
        </p>
      </div>

      {sorted.length === 0 ? (
        <p className="muted">선택한 클라우드의 측정 결과가 없습니다.</p>
      ) : (
        <table className="results">
          <thead>
            <tr>
              <th className="num">순위</th>
              <th>클라우드</th>
              <th>리전</th>
              {/* aria-sort: 화면 낭독기에 "이 열로 오름차순 정렬됨"을 알려 준다 */}
              <th className="num" aria-sort={sortKey === "tcp" ? "ascending" : undefined}>
                TCP 연결{sortKey === "tcp" && " ▲"}
              </th>
              <th className="num" aria-sort={sortKey === "http" ? "ascending" : undefined}>
                HTTP 응답{sortKey === "http" && " ▲"}
              </th>
              <th>상태</th>
            </tr>
          </thead>
          <tbody>
            {sorted.map((r, index) => (
              <tr
                key={r.regionId}
                className={r.regionId === selectedRegionId ? "selected" : undefined}
                onClick={() => onSelect(r.regionId)}
              >
                <td className="num">{index + 1}</td>
                <td>{providerLabel(r.provider)}</td>
                <td>
                  {/* 키보드(Tab + Enter)로도 선택할 수 있도록 버튼으로 만든다 */}
                  <button
                    type="button"
                    className="link"
                    onClick={(e) => {
                      e.stopPropagation(); // 줄(tr)의 onClick 이 한 번 더 실행되지 않게
                      onSelect(r.regionId);
                    }}
                  >
                    {r.name}
                  </button>{" "}
                  <span className="muted">{r.code}</span>
                </td>
                {/* 정렬 기준인 열의 숫자를 굵게 */}
                <td className={sortKey === "tcp" ? "num strong" : "num"}>{formatMs(r.tcpMs)}</td>
                <td className={sortKey === "http" ? "num strong" : "num"}>{formatMs(r.latencyMs)}</td>
                <td>
                  <span className={`status status-${r.status.toLowerCase()}`}>{STATUS_TEXT[r.status]}</span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </>
  );
}
