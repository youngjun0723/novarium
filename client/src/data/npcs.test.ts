import { describe, expect, it } from 'vitest';
import { markerPoint, reachable } from '../world/links';
import { parseMap } from '../world/tilemap';
import { MAPS } from './maps';
import { NPCS } from './npcs';

describe('NPC 레지스트리', () => {
  it('학교장, MVP 마을 수호관 2명, 돌봄소 조교, 가구점 주인이 있다', () => {
    expect(NPCS.map((n) => n.code).sort()).toEqual([
      'dorkan',
      'pippin',
      'principal',
      'rosalyn',
      'seira',
    ]);
  });

  it('상점: 도르칸은 잿불 대장간, 세이라는 서리 공방, 피핀은 돌봄소 먹이 (docs/03 §7.2)', () => {
    const shops = Object.fromEntries(NPCS.map((n) => [n.code, n.shop]));
    expect(shops).toEqual({
      principal: undefined,
      dorkan: 'EMBER_FORGE',
      seira: 'FROST_WORKSHOP',
      pippin: 'NURSERY',
      rosalyn: 'ROSALYN_FURNITURE',
    });
  });

  it.each(NPCS)('$code: 맵에 자리 마커가 하나 있고 그 칸은 지나갈 수 없다', (npc) => {
    const map = parseMap(MAPS[npc.map].rows, MAPS[npc.map].legend);
    const p = markerPoint(map, npc.marker);
    expect(map.solid[p.y][p.x]).toBe(true);
  });

  it.each(NPCS)('$code: 스폰에서 NPC 바로 옆 칸까지 걸어갈 수 있다 (말을 걸 수 있다)', (npc) => {
    const map = parseMap(MAPS[npc.map].rows, MAPS[npc.map].legend);
    const p = markerPoint(map, npc.marker);
    const seen = reachable(map.solid, map.spawn);
    const neighbors = [
      [p.x + 1, p.y],
      [p.x - 1, p.y],
      [p.x, p.y + 1],
      [p.x, p.y - 1],
    ];
    expect(neighbors.some(([x, y]) => seen.has(`${x},${y}`))).toBe(true);
  });

  it.each(NPCS)('$code: 대사가 비어 있지 않고 한 줄이 대화창에 들어간다 (60자 이하)', (npc) => {
    expect(npc.lines.length).toBeGreaterThan(0);
    for (const line of npc.lines) expect(line.length).toBeLessThanOrEqual(60);
  });
});
