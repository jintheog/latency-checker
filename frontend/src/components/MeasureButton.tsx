/**
 * "지금 측정" 버튼.
 *  - 측정 중: "측정 중…" 으로 바뀌고 눌리지 않음
 *  - 쿨다운 중(서버가 429 를 준 뒤): "N초 후 다시 측정" 카운트다운
 */
export default function MeasureButton({
  measuring,
  cooldownLeft,
  onClick,
}: {
  measuring: boolean;
  cooldownLeft: number;
  onClick: () => void;
}) {
  const disabled = measuring || cooldownLeft > 0;

  let label = "지금 측정";
  if (measuring) label = "측정 중…";
  else if (cooldownLeft > 0) label = `${cooldownLeft}초 후 다시 측정`;

  return (
    <button type="button" className="primary" disabled={disabled} onClick={onClick}>
      {label}
    </button>
  );
}
