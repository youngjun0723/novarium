// 서리호수 마을 (서리 마을) — 얼어붙은 호수 위 등불 마을 (docs/02-세계관.md). 오리지널 배치.
import type { Legend } from '../../world/tilemap';
import { Tile } from '../../world/tiles';

export const FROST_MAP: readonly string[] = [
  '########################',
  '#....O..........O......#',
  '#..::::::::::::::::::..#',
  '#..::::::WWWW::::::::..#',
  '#..:::::WWWWWW:::::::..#',
  '#..::::::WWWW::::::::..#',
  '#..::::::::::::::::::..#',
  '#R....................RP',
  '#.......SY............a>',
  '#O....................O#',
  '#...........@..........#',
  '#......................#',
  '###########h############',
  '########################',
];

const snow = (x: number, y: number) => ((x + y * 2) % 4 === 0 ? Tile.SNOW_ALT : Tile.SNOW);

export const FROST_LEGEND: Legend = {
  '#': { tile: Tile.FROST_ROCK, solid: true },
  '.': { tile: snow, solid: false },
  '@': { tile: snow, solid: false, marker: 'spawn' },
  ':': { tile: Tile.ICE, solid: false },
  // 아직 얼지 않은 호수 한가운데
  W: { tile: Tile.WATER, solid: true },
  R: { tile: Tile.SNOW_BOULDER, solid: true },
  O: { tile: Tile.LANTERN, solid: true, marker: 'lantern' },
  // 얼음 조각가 수호관 세이라의 조각상 (M3-3에서 NPC가 선다)
  S: { tile: Tile.SCULPTURE, solid: true, marker: 'sculpture' },
  Y: { tile: snow, solid: true, marker: 'npc-seira' },
  h: { tile: Tile.PORTAL_HOME, solid: false, marker: 'door-hub' },
  // 동쪽 끝: 얼음안개 물가 가는 길
  '>': { tile: snow, solid: false, marker: 'door-field' },
  a: { tile: snow, solid: false, marker: 'arrive-field' },
  P: { tile: Tile.SIGNPOST_FROST, solid: true },
};
