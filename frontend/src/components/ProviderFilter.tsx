import type { Provider } from "@/lib/types";

/** 필터 값: 특정 클라우드 하나, 또는 "ALL"(전체) */
export type ProviderOption = Provider | "ALL";

const OPTIONS: { value: ProviderOption; label: string }[] = [
  { value: "ALL", label: "전체" },
  { value: "AWS", label: "AWS" },
  { value: "GCP", label: "GCP" },
  { value: "AZURE", label: "Azure" },
  { value: "ZADARA", label: "Zadara" },
];

/**
 * 클라우드별 필터 버튼 줄.
 *
 * React 컴포넌트 = "화면 조각을 돌려주는 함수". 괄호 안의 값(props)은 부모가 넘겨주는 입력이다.
 *  - value: 지금 선택된 값
 *  - onChange: 버튼을 누르면 부모에게 "이걸로 바꿔 줘"라고 알리는 콜백 (Java 의 리스너와 비슷)
 * 이 컴포넌트는 상태를 직접 갖지 않고, 부모(page.tsx)가 상태를 관리한다.
 */
export default function ProviderFilter({
  value,
  onChange,
}: {
  value: ProviderOption;
  onChange: (value: ProviderOption) => void;
}) {
  return (
    <div className="filter" role="group" aria-label="클라우드 필터">
      {OPTIONS.map((option) => (
        <button
          key={option.value}
          type="button"
          className={option.value === value ? "chip chip-active" : "chip"}
          aria-pressed={option.value === value}
          onClick={() => onChange(option.value)}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}

/** 표·드롭다운에서 쓰는 표시용 이름 */
export function providerLabel(provider: Provider): string {
  return OPTIONS.find((o) => o.value === provider)?.label ?? provider;
}
