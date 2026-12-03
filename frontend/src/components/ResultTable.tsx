import type { MeasurementResult, MeasurementStatus } from "@/lib/types";
import { formatMs } from "@/lib/time";
import { providerLabel } from "./ProviderFilter";

/** 상태는 색만으로 구분하지 않고 아이콘 + 글자를 함께 보여 준다 (색약 사용자 고려) */
const STATUS_TEXT: Record<MeasurementStatus, string> = {
  OK: "✓ 정상",
  TIMEOUT: "⏱ 시간 초과",
  ERROR: "✕ 오류",
};

/**
 * 측정 결과 표. results 는 서버가 이미 TCP 빠른 순으로 정렬해서 주므로 순서를 그대로 쓴다.
 * 줄을 누르면 onSelect 로 그 리전 id 를 부모에게 알려서, 아래 이력 그래프가 그 리전으로 바뀐다.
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
  if (results.length === 0) {
    return <p className="muted">선택한 클라우드의 측정 결과가 없습니다.</p>;
  }

  return (
    <table className="results">
      <thead>
        <tr>
          <th className="num">순위</th>
          <th>클라우드</th>
          <th>리전</th>
          <th className="num" title="TCP 3-way handshake 시간. 네트워크 거리 비교 기준">
            TCP 연결 ▲
          </th>
          <th className="num" title="HTTP HEAD 응답 시간. 서버 처리 시간 포함 (참고값)">
            HTTP 응답
          </th>
          <th>상태</th>
        </tr>
      </thead>
      <tbody>
        {results.map((r, index) => (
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
            <td className="num strong">{formatMs(r.tcpMs)}</td>
            <td className="num">{formatMs(r.latencyMs)}</td>
            <td>
              <span className={`status status-${r.status.toLowerCase()}`}>{STATUS_TEXT[r.status]}</span>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
