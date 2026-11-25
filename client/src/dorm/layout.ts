// 기숙사 배치 계산 (Phaser 없음, Vitest). 서버 DormLayout과 같은 규칙으로 '놓을 수 있나'를 미리 보여 주기만 한다 —
// 범위·겹침·보유 판정은 저장할 때 서버가 다시 한다 (docs/03 §8).
import type { DormFurniture, DormRoom } from '../api';

export type Rotation = 0 | 90 | 180 | 270;

export interface Spot {
  itemCode: string;
  x: number;
  y: number;
  rotation: Rotation;
}

export interface Size {
  width: number;
  height: number;
}

export type Sizes = Readonly<Record<string, Size>>;

export type PlaceCheck = 'OK' | 'OUT' | 'OVERLAP' | 'NONE_LEFT';

export const PLACE_TEXT: Readonly<Record<Exclude<PlaceCheck, 'OK'>, string>> = {
  OUT: '방 밖으로 나가요',
  OVERLAP: '다른 가구와 겹쳐요',
  NONE_LEFT: '남은 가구가 없어요',
};

/** 회전을 반영한 차지 크기: 90·270도면 가로·세로가 바뀐다 */
export function footprint(size: Size, rotation: Rotation): Size {
  return rotation % 180 === 0 ? size : { width: size.height, height: size.width };
}

export function nextRotation(rotation: Rotation): Rotation {
  return ((rotation + 90) % 360) as Rotation;
}

export function toRotation(n: number): Rotation {
  return n === 90 || n === 180 || n === 270 ? n : 0;
}

function cells(spot: Spot, sizes: Sizes): [number, number][] {
  const size = sizes[spot.itemCode];
  if (!size) return [];
  const f = footprint(size, spot.rotation);
  const out: [number, number][] = [];
  for (let dy = 0; dy < f.height; dy++) {
    for (let dx = 0; dx < f.width; dx++) out.push([spot.x + dx, spot.y + dy]);
  }
  return out;
}

/** 범위 → 겹침 → 남은 개수 순 (서버와 같은 순서). left는 이 가구를 더 놓을 수 있는 개수 */
export function checkPlace(
  room: Size,
  layout: readonly Spot[],
  candidate: Spot,
  sizes: Sizes,
  left: number,
): PlaceCheck {
  const size = sizes[candidate.itemCode];
  if (!size) return 'NONE_LEFT';
  const f = footprint(size, candidate.rotation);
  if (
    candidate.x < 0 ||
    candidate.y < 0 ||
    candidate.x > room.width - f.width ||
    candidate.y > room.height - f.height
  ) {
    return 'OUT';
  }
  const taken = new Set(layout.flatMap((s) => cells(s, sizes)).map(([x, y]) => `${x},${y}`));
  if (cells(candidate, sizes).some(([x, y]) => taken.has(`${x},${y}`))) return 'OVERLAP';
  if (left <= 0) return 'NONE_LEFT';
  return 'OK';
}

/** (x, y) 칸을 차지한 배치의 번호 (없으면 -1) */
export function placedAt(layout: readonly Spot[], sizes: Sizes, x: number, y: number): number {
  return layout.findIndex((s) => cells(s, sizes).some(([cx, cy]) => cx === x && cy === y));
}

/** 가구마다 더 놓을 수 있는 개수 = 가진 수 - 지금 배치에 놓은 수 */
export function remaining(
  furniture: readonly DormFurniture[],
  layout: readonly Spot[],
): Map<string, number> {
  const left = new Map(furniture.map((f) => [f.itemCode, f.owned]));
  for (const s of layout) left.set(s.itemCode, (left.get(s.itemCode) ?? 0) - 1);
  return left;
}

const spotKey = (s: Spot) => `${s.itemCode}@${s.x},${s.y},${s.rotation}`;

/** 저장한 배치와 달라졌나. 놓인 자리로만 본다 — 들었다가 같은 자리에 다시 놓아 순서만 바뀐 건 그대로 (리뷰 반영) */
export function layoutChanged(saved: readonly Spot[], current: readonly Spot[]): boolean {
  if (saved.length !== current.length) return true;
  const a = saved.map(spotKey).sort();
  const b = current.map(spotKey).sort();
  return a.some((k, i) => k !== b[i]);
}

/** 서버 응답에서 가구 크기 표 (가진 가구 + 놓인 가구) */
export function sizesOf(room: DormRoom): Sizes {
  const sizes: Record<string, Size> = {};
  for (const f of room.furniture) sizes[f.itemCode] = { width: f.width, height: f.height };
  for (const p of room.placements) sizes[p.itemCode] = { width: p.width, height: p.height };
  return sizes;
}
