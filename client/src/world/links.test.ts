import { describe, expect, it } from 'vitest';
import { linkAt, linkIndex, markerPoint, reachable } from './links';
import { parseMap, type Legend } from './tilemap';

const LEGEND: Legend = {
  '#': { tile: 1, solid: true },
  '.': { tile: 0, solid: false },
  '@': { tile: 0, solid: false, marker: 'spawn' },
  D: { tile: 2, solid: false, marker: 'door-a' },
  E: { tile: 2, solid: false, marker: 'arrive-a' },
};

const map = parseMap(['##D##', '#.E.#', '#.@.#', '#####'], LEGEND);

describe('linkIndex / linkAt', () => {
  it('문 마커 위치로 링크를 찾는다', () => {
    const index = linkIndex(map, { 'door-a': { to: 'village', arrive: 'spawn' } });

    expect(linkAt(index, 2, 0)).toEqual({ to: 'village', arrive: 'spawn' });
    expect(linkAt(index, 2, 1)).toBeUndefined();
  });

  it('맵에 없는 문 마커로 링크를 걸면 거부한다', () => {
    expect(() => linkIndex(map, { 'door-x': { to: 'village', arrive: 'spawn' } })).toThrow(
      /door-x/,
    );
  });
});

describe('markerPoint', () => {
  it('하나뿐인 마커의 위치를 준다', () => {
    expect(markerPoint(map, 'arrive-a')).toEqual({ x: 2, y: 1 });
  });

  it('없는 마커는 거부한다', () => {
    expect(() => markerPoint(map, 'nope')).toThrow(/nope/);
  });
});

describe('reachable', () => {
  it('막히지 않은 칸만 따라 퍼진다', () => {
    const seen = reachable(map.solid, map.spawn);
    expect(seen.has('2,0')).toBe(true); // 문
    expect(seen.has('0,0')).toBe(false); // 벽
    expect(seen.size).toBe(7);
  });
});
