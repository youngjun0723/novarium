// 재바람 들판 (잿불 언덕 옆 사냥터) — 재가 바람에 날리는 검붉은 언덕길, 식은 용암 바위 (docs/02-세계관.md). 오리지널 배치.
import type { Legend } from '../../world/tilemap';
import { Tile } from '../../world/tiles';

export const ASHWIND_MAP: readonly string[] = [
  '############################',
  '#....R.....LLL.......R.....#',
  '#..m.......LL.....m........#',
  '#.....R..............LL....#',
  '#..........m.........LL..R.#',
  '#R...LL...........m........#',
  '<@........R...........R....#',
  'P.....m.......LL.....m.....#',
  '#....R.......LLL.......R...#',
  '#..LL.....m.........m......#',
  '#..LL..................R...#',
  '############################',
];

const ground = (x: number, y: number) =>
  (x * 5 + y * 7) % 6 === 0 ? Tile.EMBER_GROUND_ALT : Tile.EMBER_GROUND;

export const ASHWIND_LEGEND: Legend = {
  '#': { tile: Tile.EMBER_ROCK, solid: true },
  '.': { tile: ground, solid: false },
  '@': { tile: ground, solid: false, marker: 'spawn' },
  L: { tile: Tile.LAVA, solid: true },
  R: { tile: Tile.BOULDER, solid: true },
  // 몬스터 심볼이 사는 자리 (주변을 배회한다)
  m: { tile: ground, solid: false, marker: 'symbol' },
  '<': { tile: ground, solid: false, marker: 'door-town' },
  P: { tile: Tile.SIGNPOST_EMBER_W, solid: true },
};
