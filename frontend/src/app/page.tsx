"use client";

import { useEffect, useState } from "react";
import HistoryChart from "@/components/HistoryChart";
import MeasureButton from "@/components/MeasureButton";
import ProviderFilter, { type ProviderOption } from "@/components/ProviderFilter";
import ResultTable from "@/components/ResultTable";
import { ApiError, getLatest, getRegions, measureNow } from "@/lib/api";
import { formatClock, formatDateTime, parseServerTime } from "@/lib/time";
import type { MeasurementRun, Provider, Region } from "@/lib/types";

/** 자동 갱신 주기: 1분 */
const REFRESH_INTERVAL_MS = 60_000;

/**
 * 메인 화면 ( / ).
 *
 * "use client": 이 파일은 브라우저에서 실행된다는 표시. 버튼 클릭·상태(useState) 같은 동작이 있으면 필요하다.
 *
 * 화면 구성
 *  1. 상단: 제목 + "지금 측정" 버튼
 *  2. 최근 측정 결과 표 (클라우드 필터 포함)
 *  3. 이력 그래프 (표에서 리전을 누르면 그 리전으로 바뀜)
 *
 * 상태(state)는 이 컴포넌트가 모두 갖고, 아래 컴포넌트들에는 값과 콜백만 넘긴다.
 * → 데이터 흐름이 "위에서 아래로" 한 방향이라 추적하기 쉽다.
 */
export default function HomePage() {
  const [regions, setRegions] = useState<Region[]>([]);
  const [run, setRun] = useState<MeasurementRun | null>(null);
  const [provider, setProvider] = useState<ProviderOption>("ALL");
  const [selectedRegionId, setSelectedRegionId] = useState<number | null>(null);

  const [initialLoading, setInitialLoading] = useState(true);
  const [measuring, setMeasuring] = useState(false);
  const [cooldownLeft, setCooldownLeft] = useState(0);
  const [error, setError] = useState<string | null>(null);

  // 자동 갱신 상태: 마지막으로 서버에 확인한 시각, 마지막 자동 확인이 실패했는지
  const [lastRefreshedAt, setLastRefreshedAt] = useState<Date | null>(null);
  const [refreshFailed, setRefreshFailed] = useState(false);

  // 1) 처음 화면이 뜰 때 한 번: 리전 목록 + 최근 측정 결과를 동시에 불러온다
  useEffect(() => {
    Promise.all([getRegions(), getLatest()])
      .then(([regionList, latest]) => {
        setRegions(regionList);
        setRun(latest);
        setLastRefreshedAt(new Date());
        // 그래프 기본값: 가장 빠른 리전 (결과가 없으면 첫 리전)
        setSelectedRegionId(latest?.results[0]?.regionId ?? regionList[0]?.id ?? null);
      })
      .catch((e: Error) => setError(`데이터를 불러오지 못했습니다: ${e.message}`))
      .finally(() => setInitialLoading(false));
  }, []); // [] = 처음 한 번만 실행

  // 2) 자동 갱신: 1분마다 최근 측정 결과를 확인하고, runId 가 바뀌었을 때만 화면을 바꾼다
  useEffect(() => {
    async function refresh() {
      // 다른 탭을 보고 있을 때는 요청하지 않는다 (서버 부하·불필요한 트래픽 줄이기)
      if (document.visibilityState !== "visible") return;
      try {
        const latest = await getLatest();
        // setRun 에 함수를 넘기면 "지금 값(prev)"을 받아서 비교할 수 있다.
        // 같은 runId 면 prev 를 그대로 돌려줘서 → React 가 "안 바뀌었네" 하고 다시 그리지 않는다.
        // 새 runId 면 run 이 바뀌고 → 표가 다시 그려지고, 그래프도 refreshKey(runId)가 바뀌어 이력을 다시 불러온다.
        if (latest) setRun((prev) => (prev?.runId === latest.runId ? prev : latest));
        setLastRefreshedAt(new Date());
        setRefreshFailed(false);
      } catch {
        // 잠깐의 네트워크 오류로 화면을 비우지 않는다. 이전 결과는 그대로 두고 안내만 한다.
        setRefreshFailed(true);
      }
    }

    const timer = setInterval(refresh, REFRESH_INTERVAL_MS);
    // 다른 탭에 있다가 돌아오면 1분을 기다리지 않고 바로 확인한다
    document.addEventListener("visibilitychange", refresh);

    // 정리 함수: 화면이 사라질 때 타이머와 이벤트 리스너를 해제한다 (안 하면 계속 요청이 나감)
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", refresh);
    };
  }, []);

  // 3) 쿨다운 카운트다운: 1초마다 1씩 줄인다
  useEffect(() => {
    if (cooldownLeft <= 0) return;
    const timer = setTimeout(() => setCooldownLeft((s) => s - 1), 1000);
    return () => clearTimeout(timer);
  }, [cooldownLeft]);

  // "지금 측정" 버튼
  async function handleMeasure() {
    setMeasuring(true);
    setError(null);
    try {
      const result = await measureNow();
      setRun(result);
      setLastRefreshedAt(new Date());
      setRefreshFailed(false);
    } catch (e) {
      if (e instanceof ApiError && e.status === 429) {
        // 쿨다운 시간은 서버(Redis)가 정한다. 프론트는 Retry-After 로 받은 남은 초만 보여 준다.
        // (WAS 가 2대여도, 다른 사람이 측정했어도 서버 값이 기준이라 항상 정확하다)
        setCooldownLeft(e.retryAfterSeconds ?? 30);
        setError(e.message);
      } else {
        setError(`측정에 실패했습니다: ${(e as Error).message}`);
      }
    } finally {
      setMeasuring(false);
    }
  }

  // 필터 적용: "ALL" 이면 전부, 아니면 같은 클라우드만 (서버 정렬 순서는 그대로 유지)
  const visibleResults = (run?.results ?? []).filter((r) => provider === "ALL" || r.provider === provider);

  // 필터 버튼에 보여 줄 클라우드: /api/regions 는 켜진(enabled) 리전만 주므로, 거기에 등장하는 클라우드만 모은다.
  // new Set(...) 으로 중복을 없앤다 (AWS 리전이 8개여도 "AWS" 는 한 번만)
  const availableProviders: Provider[] = [...new Set(regions.map((r) => r.provider))];

  return (
    <main>
      <header className="page-header">
        <div>
          <h1>Cloud Region Latency Checker</h1>
          <p className="muted">Zadara 한국 리전에서 각 클라우드 리전까지의 네트워크 지연 시간</p>
        </div>
        <MeasureButton measuring={measuring} cooldownLeft={cooldownLeft} onClick={handleMeasure} />
      </header>

      {error && <p className="error">{error}</p>}

      <section className="card">
        <div className="card-header">
          <h2>최근 측정 결과</h2>
          <ProviderFilter value={provider} providers={availableProviders} onChange={setProvider} />
        </div>

        {initialLoading && <p className="muted">불러오는 중…</p>}
        {!initialLoading && run == null && !error && (
          <p className="muted">아직 측정 기록이 없습니다. “지금 측정” 버튼을 눌러 보세요.</p>
        )}
        {run && (
          <>
            <p className="muted small">
              {formatDateTime(parseServerTime(run.startedAt))} · {run.triggerType === "MANUAL" ? "수동" : "자동"} 측정 ·
              측정 서버 <code>{run.measuredBy}</code>
            </p>
            <p className="muted small">
              {lastRefreshedAt && <>마지막 갱신 {formatClock(lastRefreshedAt)} · 1분마다 자동 확인</>}
              {refreshFailed && <span className="warn"> · 자동 갱신 실패 (이전 결과를 표시 중, 1분 뒤 다시 시도)</span>}
            </p>
            <ResultTable
              results={visibleResults}
              selectedRegionId={selectedRegionId}
              onSelect={setSelectedRegionId}
            />
          </>
        )}
      </section>

      <HistoryChart
        regions={regions}
        regionId={selectedRegionId}
        onRegionChange={setSelectedRegionId}
        refreshKey={run?.runId ?? null}
      />
    </main>
  );
}
