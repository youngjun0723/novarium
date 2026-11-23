// 룬 따라 그리기 채점 (docs/03-시스템설계.md §4.2). Phaser 없음, Vitest.
// 그린 선과 룬을 같은 수의 점으로 고르게 다시 찍고(리샘플), 순서대로 짝지은 점 사이 평균 거리로 정확도를 낸다.
// 순서대로 짝지으므로 거꾸로 그리거나 일부만 그리면 점수가 낮다. 좌표는 룬 상자 기준 0~1.
//
// 주의: 정확도는 클라이언트가 계산해 서버로 보낸다 (서버는 시간만 직접 잰다). 문서화된 수용 위험 — 서버 채점은 후속.

export interface Pt {
  x: number;
  y: number;
}

const SAMPLES = 32;
/** 평균 거리가 이만큼(상자 크기 대비)이면 0점 */
const TOLERANCE = 0.28;
/** 룬 길이의 이 비율보다 짧게 그리면 그만큼 깎는다 */
const MIN_COVERAGE = 0.8;

export function pathLength(points: readonly Pt[]): number {
  let length = 0;
  for (let i = 1; i < points.length; i++) {
    length += Math.hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y);
  }
  return length;
}

/** 경로를 따라 같은 간격으로 n개를 다시 찍는다 (첫 점·끝 점 포함) */
export function resample(points: readonly Pt[], n: number): Pt[] {
  if (points.length === 0) return [];
  const total = pathLength(points);
  if (total === 0 || n < 2) return Array.from({ length: n }, () => ({ ...points[0] }));
  const step = total / (n - 1);
  const out: Pt[] = [{ ...points[0] }];
  let carried = 0; // 이전 구간에서 남은 거리
  for (let i = 1; i < points.length && out.length < n; i++) {
    const a = points[i - 1];
    const b = points[i];
    const seg = Math.hypot(b.x - a.x, b.y - a.y);
    if (seg === 0) continue;
    let along = step - carried;
    while (along <= seg + 1e-12 && out.length < n) {
      const k = along / seg;
      out.push({ x: a.x + (b.x - a.x) * k, y: a.y + (b.y - a.y) * k });
      along += step;
    }
    carried = seg - (along - step);
  }
  // 부동소수 오차로 마지막 점이 빠지면 끝 점으로 채운다
  const last = points[points.length - 1];
  while (out.length < n) out.push({ ...last });
  out[n - 1] = { ...last };
  return out;
}

/** 그린 선이 룬을 얼마나 잘 따라갔는지 0~1 */
export function scoreStroke(drawn: readonly Pt[], rune: readonly Pt[]): number {
  if (drawn.length < 2 || rune.length < 2) return 0;
  const a = resample(drawn, SAMPLES);
  const b = resample(rune, SAMPLES);
  let sum = 0;
  for (let i = 0; i < SAMPLES; i++) sum += Math.hypot(a[i].x - b[i].x, a[i].y - b[i].y);
  const closeness = Math.max(0, 1 - sum / SAMPLES / TOLERANCE);
  const coverage = Math.min(1, pathLength(drawn) / pathLength(rune) / MIN_COVERAGE);
  return Math.min(1, Math.max(0, closeness * coverage));
}
