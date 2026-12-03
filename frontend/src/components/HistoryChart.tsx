"use client";

import { useEffect, useState } from "react";
import {
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { getHistory } from "@/lib/api";
import { formatDateTime, formatMs, parseServerTime, toServerTime } from "@/lib/time";
import type { HistoryPoint, Region } from "@/lib/types";
import { providerLabel } from "./ProviderFilter";

/** 조회 기간 선택지 */
const RANGES = [
  { key: "1h", label: "1시간", hours: 1 },
  { key: "24h", label: "24시간", hours: 24 },
  { key: "7d", label: "7일", hours: 24 * 7 },
] as const;
type RangeKey = (typeof RANGES)[number]["key"];

/** 선 색 (두 선이 색약 사용자에게도 구분되도록 검증된 파랑/주황 조합) */
const TCP_COLOR = "#257de0";
const HTTP_COLOR = "#f47230";

/** 그래프용으로 바꾼 점 하나. t = x축(밀리초 타임스탬프) */
type ChartPoint = { t: number; tcpMs: number | null; latencyMs: number | null };

/**
 * 리전별 이력 그래프.
 *
 * useState: 컴포넌트가 기억하는 값. 값이 바뀌면 React 가 화면을 다시 그린다.
 * useEffect: "이 값들이 바뀔 때마다 이 작업을 해라". 여기서는 리전/기간/최신 측정이 바뀌면 이력을 다시 불러온다.
 */
export default function HistoryChart({
  regions,
  regionId,
  onRegionChange,
  refreshKey,
}: {
  regions: Region[];
  regionId: number | null;
  onRegionChange: (regionId: number) => void;
  /** 새 측정이 끝나면 바뀌는 값(최근 runId). 바뀌면 그래프를 새로 불러온다 */
  refreshKey: number | null;
}) {
  const [rangeKey, setRangeKey] = useState<RangeKey>("24h");
  const [points, setPoints] = useState<HistoryPoint[]>([]);
  const [domain, setDomain] = useState<[number, number]>([0, 0]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (regionId == null) return;

    // 응답이 늦게 도착했는데 그 사이 사용자가 다른 리전을 골랐다면, 늦은 응답은 버린다
    let ignore = false;

    const hours = RANGES.find((r) => r.key === rangeKey)!.hours;
    const to = new Date();
    const from = new Date(to.getTime() - hours * 60 * 60 * 1000);

    setLoading(true);
    setError(null);
    getHistory(regionId, toServerTime(from), toServerTime(to))
      .then((data) => {
        if (ignore) return;
        setPoints(data);
        setDomain([from.getTime(), to.getTime()]);
      })
      .catch((e: Error) => {
        if (!ignore) setError(e.message);
      })
      .finally(() => {
        if (!ignore) setLoading(false);
      });

    // 정리 함수: 다음 useEffect 가 실행되기 전에 호출된다
    return () => {
      ignore = true;
    };
  }, [regionId, rangeKey, refreshKey]);

  // x축 눈금: 조회 기간을 6등분한 시각 (자동으로 두면 데이터가 몰린 곳에만 눈금이 생길 수 있다)
  const ticks = Array.from({ length: 7 }, (_, i) => domain[0] + ((domain[1] - domain[0]) * i) / 6);

  const chartData: ChartPoint[] = points.map((p) => ({
    t: parseServerTime(p.measuredAt),
    tcpMs: p.tcpMs,
    latencyMs: p.latencyMs,
  }));

  return (
    <section className="card">
      <div className="card-header">
        <h2>이력 그래프</h2>
        <div className="controls">
          <select
            aria-label="리전 선택"
            value={regionId ?? ""}
            onChange={(e) => onRegionChange(Number(e.target.value))}
          >
            {regionId == null && <option value="">리전을 선택하세요</option>}
            {regions.map((r) => (
              <option key={r.id} value={r.id}>
                {providerLabel(r.provider)} · {r.name} ({r.code})
              </option>
            ))}
          </select>
          <div className="filter" role="group" aria-label="조회 기간">
            {RANGES.map((r) => (
              <button
                key={r.key}
                type="button"
                className={r.key === rangeKey ? "chip chip-active" : "chip"}
                aria-pressed={r.key === rangeKey}
                onClick={() => setRangeKey(r.key)}
              >
                {r.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      {error && <p className="error">{error}</p>}
      {regionId == null && <p className="muted">위 표에서 리전을 누르거나 드롭다운에서 선택하세요.</p>}
      {regionId != null && !error && chartData.length === 0 && !loading && (
        <p className="muted">이 기간에 측정 기록이 없습니다. 자동 측정은 10분마다 실행됩니다.</p>
      )}

      {chartData.length > 0 && (
        <>
          <div className={loading ? "chart loading" : "chart"}>
            <ResponsiveContainer width="100%" height={320}>
              <LineChart data={chartData} margin={{ top: 8, right: 16, bottom: 0, left: 0 }}>
                <CartesianGrid stroke="#e5e5e5" vertical={false} />
                <XAxis
                  dataKey="t"
                  type="number"
                  scale="time"
                  domain={domain}
                  ticks={ticks}
                  tickFormatter={formatDateTime}
                  tick={{ fill: "#666", fontSize: 12 }}
                  stroke="#ccc"
                  minTickGap={24}
                />
                <YAxis
                  unit=" ms"
                  tick={{ fill: "#666", fontSize: 12 }}
                  stroke="#ccc"
                  width={64}
                />
                {/* 마우스를 올리면 세로선 + 그 시각의 두 값을 보여 준다 */}
                <Tooltip
                  labelFormatter={(t) => formatDateTime(Number(t))}
                  formatter={(value) => formatMs(typeof value === "number" ? value : null)}
                />
                {/* 범례: 기준값인 TCP 를 먼저, 글자는 기본 글자색으로 (색은 옆의 선 아이콘이 담당) */}
                <Legend
                  itemSorter={(item) => (item.dataKey === "tcpMs" ? 0 : 1)}
                  formatter={(value) => <span style={{ color: "#191919" }}>{value}</span>}
                />
                {/* connectNulls={false}: 측정 실패(null) 구간은 선을 끊어서 "빈 곳"이 보이게 한다 */}
                <Line
                  name="TCP 연결"
                  dataKey="tcpMs"
                  stroke={TCP_COLOR}
                  strokeWidth={2}
                  dot={false}
                  activeDot={{ r: 4 }}
                  connectNulls={false}
                  isAnimationActive={false}
                />
                <Line
                  name="HTTP 응답"
                  dataKey="latencyMs"
                  stroke={HTTP_COLOR}
                  strokeWidth={2}
                  dot={false}
                  activeDot={{ r: 4 }}
                  connectNulls={false}
                  isAnimationActive={false}
                />
              </LineChart>
            </ResponsiveContainer>
          </div>

          {/* 그래프를 읽기 어려운 경우(스크린 리더, 정확한 값 확인)를 위한 표 보기 */}
          <details>
            <summary>표로 보기 ({points.length}건)</summary>
            <table className="results compact">
              <thead>
                <tr>
                  <th>측정 시각</th>
                  <th className="num">TCP 연결</th>
                  <th className="num">HTTP 응답</th>
                  <th>상태</th>
                  <th>방식</th>
                  <th>측정 서버</th>
                </tr>
              </thead>
              <tbody>
                {[...points].reverse().map((p) => (
                  <tr key={p.runId}>
                    <td>{formatDateTime(parseServerTime(p.measuredAt))}</td>
                    <td className="num">{formatMs(p.tcpMs)}</td>
                    <td className="num">{formatMs(p.latencyMs)}</td>
                    <td>{p.status}</td>
                    <td>{p.triggerType === "MANUAL" ? "수동" : "자동"}</td>
                    <td>{p.measuredBy}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </details>
        </>
      )}
    </section>
  );
}
