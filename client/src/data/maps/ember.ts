// 잿불 언덕 (불 마을) — 화산 기슭의 대장간 마을, 밤에도 붉게 빛남 (docs/02-세계관.md). 오리지널 배치.
import type { Legend } from '../../world/tilemap';
import { Tile } from '../../world/tiles';

export const EMBER_MAP: readonly string[] = [
  '########################',
  '#LLL..........T......LL#',
  '#LL..................RL#',
  '#L....b........b......##',
  '#...........D..........#',
  '#..R.......AA.......R..P',
  '#.....................a>',
  '#T....................T#',
  '#......................#',
  '#..LL..............LL..#',
  '#..LL.......@.......LL.#',
  '#......................#',
  '###########h############',
  '########################',
];

const ground = (x: number, y: number) =>
  (x * 7 + y * 3) % 5 === 0 ? Tile.EMBER_GROUND_ALT : Tile.EMBER_GROUND;

export const EMBER_LEGEND: Legend = {
  '#': { tile: Tile.EMBER_ROCK, solid: true },
  '.': { tile: ground, solid: false },
  '@': { tile: ground, solid: false, marker: 'spawn' },
  L: { tile: Tile.LAVA, solid: true },
  R: { tile: Tile.BOULDER, solid: true },
  // 대장장이 수호관 도르칸의 모루 (M3-3에서 NPC가 선다)
  A: { tile: Tile.ANVIL, solid: true, marker: 'anvil' },
  T: { tile: Tile.TORCH_STAND, solid: true, marker: 'torch' },
  b: { tile: ground, solid: true, marker: 'brazier' },
  D: { tile: ground, solid: true, marker: 'npc-dorkan' },
  h: { tile: Tile.PORTAL_HOME, solid: false, marker: 'door-hub' },
  // 동쪽 끝: 재바람 들판 가는 길
  '>': { tile: ground, solid: false, marker: 'door-field' },
  a: { tile: ground, solid: false, marker: 'arrive-field' },
  P: { tile: Tile.SIGNPOST_EMBER, solid: true },
};
