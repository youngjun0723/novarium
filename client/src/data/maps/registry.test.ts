import { describe, expect, it } from 'vitest';
import { linkIndex, markerPoint, reachable } from '../../world/links';
import { parseMap } from '../../world/tilemap';
import { MAPS, type MapId } from './index';

const ids = Object.keys(MAPS) as MapId[];
const parsed = Object.fromEntries(ids.map((id) => [id, parseMap(MAPS[id].rows, MAPS[id].legend)]));

describe('맵 레지스트리', () => {
  it('본관과 MVP 마을 2곳이 있다', () => {
    expect([...ids].sort()).toEqual(['ember', 'frost', 'hub']);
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
});
