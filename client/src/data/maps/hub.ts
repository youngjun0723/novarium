// 노바리움 본관 (허브). 오리지널 배치 — docs/02-세계관.md §2:
// 둥근 중앙 홀 바닥에 네 원소 문양, 위쪽 벽에 각 마을로 이어지는 이동문.
import type { Legend } from '../../world/tilemap';
import { Tile } from '../../world/tiles';

export const HUB_MAP: readonly string[] = [
  '##############################',
  '#####f#####i######n#####s#####',
  '#....F.....I.................#',
  '#..P......................P..#',
  '#............................#',
  '#.........~~~~~~~~~~.........#',
  '#.........~~~1122~~~.........#',
  '#..P......~~~3344~~~......P..#',
  '#.........~~~~~~~~~~.........#',
  'G..........................Dd#',
  '#.............E..............#',
  '#..P..........HH..........P..#',
  '#............................#',
  '#.B.......................K..#',
  '#............................#',
  '#.............@..............#',
  '##############################',
];

const floor = (x: number, y: number) => ((x + y) % 2 === 0 ? Tile.FLOOR : Tile.FLOOR_ALT);

export const HUB_LEGEND: Legend = {
  '#': { tile: Tile.WALL, solid: true },
  '.': { tile: floor, solid: false },
  '@': { tile: floor, solid: false, marker: 'spawn' },
  // 마을에서 돌아오면 나타나는 자리 (각 이동문 바로 앞)
  F: { tile: floor, solid: false, marker: 'arrive-fire' },
  I: { tile: floor, solid: false, marker: 'arrive-frost' },
  P: { tile: Tile.PILLAR, solid: true },
  '~': { tile: Tile.CARPET, solid: false },
  '1': { tile: Tile.EMBLEM_FIRE, solid: false },
  '2': { tile: Tile.EMBLEM_FROST, solid: false },
  '3': { tile: Tile.EMBLEM_NATURE, solid: false },
  '4': { tile: Tile.EMBLEM_STORM, solid: false },
  // MVP 마을 문은 열림 (M3-2에서 밟으면 이동), 후속 마을 문은 봉인
  f: { tile: Tile.DOOR_FIRE, solid: false, marker: 'door-fire' },
  i: { tile: Tile.DOOR_FROST, solid: false, marker: 'door-frost' },
  n: { tile: Tile.DOOR_NATURE_SEALED, solid: true, marker: 'door-nature' },
  s: { tile: Tile.DOOR_STORM_SEALED, solid: true, marker: 'door-storm' },
  H: { tile: Tile.PODIUM, solid: true, marker: 'podium' },
  B: { tile: Tile.BOARD, solid: true, marker: 'board' },
  // NPC가 서는 칸 (지나갈 수 없음). 누가 서는지는 src/data/npcs.ts
  E: { tile: Tile.CARPET, solid: true, marker: 'npc-principal' },
  K: { tile: floor, solid: true, marker: 'npc-pippin' },
  // 온실 쉼터 유리문 (말 걸듯 다가가 Space·E로 들어간다)
  G: { tile: Tile.GREENHOUSE_DOOR, solid: true, marker: 'greenhouse' },
  // 동쪽 벽 바로 안쪽의 기숙사 별채 아치문 (마을 이동문처럼 테두리 안 칸, 밟으면 이동, M7-5b)과 별채에서 돌아오면 서는 자리
  d: { tile: Tile.DORM_ARCH, solid: false, marker: 'door-dorm' },
  D: { tile: floor, solid: false, marker: 'arrive-dorm' },
};
