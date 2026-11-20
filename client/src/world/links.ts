// 맵 사이 이동: 문 마커 → (목적지 맵, 도착 마커). Phaser에 의존하지 않는다.
import type { ParsedMap, Point } from './tilemap';

export interface MapLink {
  /** 목적지 맵 id */
  to: string;
  /** 목적지 맵에서 나타날 마커 이름 ('spawn' 가능) */
  arrive: string;
}

export type LinkIndex<L extends MapLink = MapLink> = ReadonlyMap<string, L>;

const key = (x: number, y: number) => `${x},${y}`;

/** 문 마커가 놓인 모든 칸 → 링크. 맵에 없는 마커로 링크를 걸면 바로 실패시킨다 (오타 방지) */
export function linkIndex<L extends MapLink>(
  map: ParsedMap,
  links: Readonly<Record<string, L>>,
): LinkIndex<L> {
  const index = new Map<string, L>();
  for (const [marker, link] of Object.entries(links)) {
    const points = map.markers[marker];
    if (!points?.length) throw new Error(`링크 마커 '${marker}'가 맵에 없습니다`);
    for (const p of points) index.set(key(p.x, p.y), link);
  }
  return index;
}

export function linkAt<L extends MapLink>(
  index: LinkIndex<L>,
  x: number,
  y: number,
): L | undefined {
  return index.get(key(x, y));
}

/** 하나뿐인 마커의 위치 */
export function markerPoint(map: ParsedMap, name: string): Point {
  const points = name === 'spawn' ? [map.spawn] : map.markers[name];
  if (points?.length !== 1) {
    throw new Error(`마커 '${name}'는 맵에 하나 있어야 합니다 (지금 ${points?.length ?? 0}개)`);
  }
  return points[0];
}

/** start에서 막히지 않은 칸만 상하좌우로 따라가며 닿는 칸들 ("x,y") */
export function reachable(solid: readonly boolean[][], start: Point): Set<string> {
  const seen = new Set<string>();
  const stack: Point[] = [start];
  for (let next = stack.pop(); next; next = stack.pop()) {
    const { x, y } = next;
    const k = key(x, y);
    if (seen.has(k) || solid[y]?.[x] !== false) continue;
    seen.add(k);
    stack.push({ x: x + 1, y }, { x: x - 1, y }, { x, y: y + 1 }, { x, y: y - 1 });
  }
  return seen;
}
