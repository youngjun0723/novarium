import { describe, expect, it } from 'vitest';
import { linkIndex, markerPoint, reachable } from '../../world/links';
import { parseMap } from '../../world/tilemap';
import { MAPS, type MapId } from './index';

const ids = Object.keys(MAPS) as MapId[];
const parsed = Object.fromEntries(ids.map((id) => [id, parseMap(MAPS[id].rows, MAPS[id].legend)]));

describe('맵 레지스트리', () => {
  it('본관, MVP 마을 2곳, 들판 2곳, 기숙사 별채가 있다', () => {
    expect([...ids].sort()).toEqual(['ashwind', 'dorm', 'ember', 'frost', 'frostmist', 'hub']);
  });

  it('본관 ↔ 기숙사 별채를 왕복할 수 있고, 별채에 내 방 문이 있다', () => {
    expect(Object.values(MAPS.hub.links).some((l) => l.to === 'dorm')).toBe(true);
    expect(Object.values(MAPS.dorm.links).some((l) => l.to === 'hub')).toBe(true);
    expect(MAPS.dorm.spots).toEqual([{ marker: 'room', kind: 'room' }]);
  });

  it.each(ids)('%s: 모든 문 링크의 마커가 맵에 있고 밟을 수 있다', (id) => {
    const map = parsed[id];
    expect(() => linkIndex(map, MAPS[id].links)).not.toThrow();
    for (const marker of Object.keys(MAPS[id].links)) {
      const p = markerPoint(map, marker);
      expect(map.solid[p.y][p.x]).toBe(false);
    }
  });

  it.each(ids)('%s: 링크의 목적지 맵과 도착 지점이 존재하고 밟을 수 있다', (id) => {
    for (const link of Object.values(MAPS[id].links)) {
      expect(ids).toContain(link.to);
      const target = parsed[link.to];
      const p = markerPoint(target, link.arrive);
      expect(target.solid[p.y][p.x]).toBe(false);
    }
  });

  it.each(ids)(
    '%s: 도착 지점이 문 위가 아니다 (도착하자마자 다시 이동하는 무한 반복 방지)',
    (id) => {
      for (const link of Object.values(MAPS[id].links)) {
        const target = parsed[link.to];
        const arrive = markerPoint(target, link.arrive);
        const doors = Object.keys(MAPS[link.to].links).map((m) => markerPoint(target, m));
        expect(doors).not.toContainEqual(arrive);
      }
    },
  );

  it.each(ids)('%s: 어느 도착 지점에서든 그 맵의 모든 문까지 걸어갈 수 있다', (id) => {
    const map = parsed[id];
    const arrivals = ids
      .flatMap((other) => Object.values(MAPS[other].links))
      .filter((link) => link.to === id)
      .map((link) => markerPoint(map, link.arrive));
    for (const start of [map.spawn, ...arrivals]) {
      const seen = reachable(map.solid, start);
      for (const marker of Object.keys(MAPS[id].links)) {
        const door = markerPoint(map, marker);
        expect(seen.has(`${door.x},${door.y}`)).toBe(true);
      }
    }
  });

  it('본관 ↔ 각 마을을 왕복할 수 있다', () => {
    for (const village of ['ember', 'frost'] as const) {
      const go = Object.values(MAPS.hub.links).find((l) => l.to === village);
      const back = Object.values(MAPS[village].links).find((l) => l.to === 'hub');
      expect(go).toBeDefined();
      expect(back).toBeDefined();
    }
  });

  it('각 마을 ↔ 그 마을의 들판을 왕복할 수 있다', () => {
    for (const [village, field] of [
      ['ember', 'ashwind'],
      ['frost', 'frostmist'],
    ] as const) {
      expect(Object.values(MAPS[village].links).some((l) => l.to === field)).toBe(true);
      expect(Object.values(MAPS[field].links).some((l) => l.to === village)).toBe(true);
    }
  });

  it('본관에 온실 쉼터 자리가 있고, 칸은 막혀 있으며 스폰에서 바로 옆까지 걸어갈 수 있다', () => {
    expect(MAPS.hub.spots).toEqual([
      { marker: 'greenhouse', kind: 'rest' },
      { marker: 'board', kind: 'quests' },
    ]);
    for (const id of ids) {
      const map = parsed[id];
      const seen = reachable(map.solid, map.spawn);
      for (const spot of MAPS[id].spots ?? []) {
        const p = markerPoint(map, spot.marker);
        expect(map.solid[p.y][p.x]).toBe(true);
        const near = [
          [p.x + 1, p.y],
          [p.x - 1, p.y],
          [p.x, p.y + 1],
          [p.x, p.y - 1],
        ];
        expect(near.some(([x, y]) => seen.has(`${x},${y}`))).toBe(true);
      }
    }
  });

  it('들판에만 조우가 있고, 서버 들판 코드와 심볼 자리가 맞다', () => {
    expect(MAPS.ashwind.encounter?.field).toBe('ASHWIND_PLAINS');
    expect(MAPS.frostmist.encounter?.field).toBe('FROSTMIST_SHORE');
    for (const id of ['hub', 'ember', 'frost'] as const) expect(MAPS[id].encounter).toBeUndefined();
  });

  it.each(['ashwind', 'frostmist'] as const)(
    '%s: 심볼 자리는 3곳 이상, 밟을 수 있고 도착 지점에서 걸어갈 수 있다',
    (id) => {
      const map = parsed[id];
      const marker = MAPS[id].encounter?.marker ?? '';
      const homes = map.markers[marker] ?? [];
      expect(homes.length).toBeGreaterThanOrEqual(3);
      const seen = reachable(map.solid, map.spawn);
      for (const h of homes) {
        expect(map.solid[h.y][h.x]).toBe(false);
        expect(seen.has(`${h.x},${h.y}`)).toBe(true);
      }
    },
  );
});
