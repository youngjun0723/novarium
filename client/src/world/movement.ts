export interface DirectionInput {
  up: boolean;
  down: boolean;
  left: boolean;
  right: boolean;
}

/** 방향 입력 → 속도(px/s). 대각선도 같은 속도가 되도록 정규화한다. */
export function velocityFor(input: DirectionInput, speed: number): { x: number; y: number } {
  const dx = Number(input.right) - Number(input.left);
  const dy = Number(input.down) - Number(input.up);
  if (dx === 0 && dy === 0) return { x: 0, y: 0 };
  const scale = speed / Math.hypot(dx, dy);
  return { x: dx * scale, y: dy * scale };
}
