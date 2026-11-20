import { describe, expect, it } from 'vitest';
import { HUB_LEGEND, HUB_MAP } from '../data/maps/hub';
import { parseMap, type Legend } from './tilemap';

const LEGEND: Legend = {
  '#': { tile: 1, solid: true },
  '.': { tile: 0, solid: false },
  '@': { tile: 0, solid: false, marker: 'spawn' },
  D: { tile: 2, solid: false, marker: 'door' },
};

describe('parseMap', () => {
  it('문자 격자를 타일 번호·충돌·마커로 바꾼다', () => {
    const map = parseMap(['#####', '#.@D#', '#####'], LEGEND);

    expect(map.width).toBe(5);
    expect(map.height).toBe(3);
    expect(map.tiles[1]).toEqual([1, 0, 0, 2, 1]);
    expect(map.solid[1]).toEqual([true, false, false, false, true]);
    expect(map.spawn).toEqual({ x: 2, y: 1 });
    expect(map.markers.door).toEqual([{ x: 3, y: 1 }]);
  });

  it('행 길이가 다르면 거부한다', () => {
    expect(() => parseMap(['###', '#@', '###'], LEGEND)).toThrow(/행 1/);
  });

  it('범례에 없는 문자는 거부한다', () => {
    expect(() => parseMap(['###', '#@?', '###'], LEGEND)).toThrow(/'\?'/);
  });

  it('스폰은 정확히 하나여야 한다', () => {
    expect(() => parseMap(['###', '#.#', '###'], LEGEND)).toThrow(/스폰/);
    expect(() => parseMap(['####', '#@@#', '####'], LEGEND)).toThrow(/스폰/);
  });
});

describe('본관 맵 데이터', () => {
  const map = parseMap(HUB_MAP, HUB_LEGEND);

  it('바깥 테두리는 이동문을 빼고 모두 막혀 있다 (맵 밖으로 못 나감)', () => {
    for (let x = 0; x < map.width; x++) {
      expect(map.solid[0][x]).toBe(true);
      expect(map.solid[map.height - 1][x]).toBe(true);
    }
    for (let y = 0; y < map.height; y++) {
      expect(map.solid[y][0]).toBe(true);
      expect(map.solid[y][map.width - 1]).toBe(true);
    }
  });

  it('MVP 마을 이동문 2개는 열려 있고, 후속 마을 2개는 봉인돼 있다', () => {
    const open = (key: string) => (map.markers[key] ?? []).map((p) => map.solid[p.y][p.x]);
    expect(open('door-fire')).toEqual([false]);
    expect(open('door-frost')).toEqual([false]);
    expect(open('door-nature')).toEqual([true]);
    expect(open('door-storm')).toEqual([true]);
  });

  it('스폰에서 열린 이동문까지 걸어갈 수 있다', () => {
    const reachable = flood(map.solid, map.spawn);
    for (const key of ['door-fire', 'door-frost']) {
      for (const p of map.markers[key]) expect(reachable.has(`${p.x},${p.y}`)).toBe(true);
    }
  });
});

function flood(solid: boolean[][], start: { x: number; y: number }): Set<string> {
  const seen = new Set<string>();
  const stack = [start];
  for (let next = stack.pop(); next; next = stack.pop()) {
    const { x, y } = next;
    const key = `${x},${y}`;
    if (seen.has(key) || solid[y]?.[x] !== false) continue;
    seen.add(key);
    stack.push({ x: x + 1, y }, { x: x - 1, y }, { x, y: y + 1 }, { x, y: y - 1 });
  }
  return seen;
}
