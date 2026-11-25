// 기숙사 별채 (docs/02-세계관.md §2: 원형 탑, 학생마다 방 하나). 오리지널 배치.
// 위쪽 벽에 학생 방 문들, 그중 'M'이 내 방(다가가 Space·E). 로살린 가구점은 홀 오른쪽.
import type { Legend } from '../../world/tilemap';
import { Tile } from '../../world/tiles';

export const DORM_MAP: readonly string[] = [
  '####################',
  '##r###M###r###r#####',
  '#..................#',
  '#..P..........P....#',
  '#..................#',
  '#......~~~~~~......#',
  '#......~~~~~~...R..#',
  '#......~~~~~~......#',
  '#..................#',
  '#..P.....@....P....#',
  '#........h.........#',
  '####################',
];

const floor = (x: number, y: number) => ((x + y) % 2 === 0 ? Tile.FLOOR : Tile.FLOOR_ALT);

export const DORM_LEGEND: Legend = {
  '#': { tile: Tile.WALL, solid: true },
  '.': { tile: floor, solid: false },
  '@': { tile: floor, solid: false, marker: 'spawn' },
  P: { tile: Tile.PILLAR, solid: true },
  '~': { tile: Tile.CARPET, solid: false },
  // 다른 학생들의 방 문 (장식, 들어갈 수 없음)
  r: { tile: Tile.ROOM_DOOR, solid: true },
  // 내 방 문 (온실 문처럼 다가가 Space·E)
  M: { tile: Tile.ROOM_DOOR, solid: true, marker: 'room' },
  R: { tile: floor, solid: true, marker: 'npc-rosalyn' },
  h: { tile: Tile.DORM_ARCH, solid: false, marker: 'door-hub' },
};
