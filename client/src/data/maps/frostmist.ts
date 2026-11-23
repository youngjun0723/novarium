// 얼음안개 물가 (서리호수 마을 옆 사냥터) — 안개 낀 얼음 물가 (docs/02-세계관.md). 오리지널 배치.
import type { Legend } from '../../world/tilemap';
import { Tile } from '../../world/tiles';

export const FROSTMIST_MAP: readonly string[] = [
  '############################',
  '#....::::....R.......WWW...#',
  '#..m.::::..........m.WW....#',
  '#.....::.....R.............#',
  '#R.........m........::::...#',
  '#.....WW..........m.::::...#',
  '<@.......R.............R...#',
  'P....m......::::.....m.....#',
  '#...R.......::::.......R...#',
  '#..WW.....m.........m......#',
  '#..WW..................R...#',
  '############################',
];

const snow = (x: number, y: number) => ((x * 3 + y) % 5 === 0 ? Tile.SNOW_ALT : Tile.SNOW);

export const FROSTMIST_LEGEND: Legend = {
  '#': { tile: Tile.FROST_ROCK, solid: true },
  '.': { tile: snow, solid: false },
  '@': { tile: snow, solid: false, marker: 'spawn' },
  ':': { tile: Tile.ICE, solid: false },
  W: { tile: Tile.WATER, solid: true },
  R: { tile: Tile.SNOW_BOULDER, solid: true },
  m: { tile: snow, solid: false, marker: 'symbol' },
  '<': { tile: snow, solid: false, marker: 'door-town' },
  P: { tile: Tile.SIGNPOST_FROST_W, solid: true },
};
