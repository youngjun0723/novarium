// 타일셋 안의 타일 번호. 그림은 src/gfx/tileset.ts가 같은 순서로 그린다.
export const Tile = {
  // 본관
  FLOOR: 0,
  FLOOR_ALT: 1,
  WALL: 2,
  PILLAR: 3,
  CARPET: 4,
  EMBLEM_FIRE: 5,
  EMBLEM_FROST: 6,
  EMBLEM_NATURE: 7,
  EMBLEM_STORM: 8,
  DOOR_FIRE: 9,
  DOOR_FROST: 10,
  DOOR_NATURE_SEALED: 11,
  DOOR_STORM_SEALED: 12,
  PODIUM: 13,
  BOARD: 14,
  // 잿불 언덕
  EMBER_GROUND: 15,
  EMBER_GROUND_ALT: 16,
  EMBER_ROCK: 17,
  LAVA: 18,
  ANVIL: 19,
  BOULDER: 20,
  TORCH_STAND: 21,
  // 서리호수
  SNOW: 22,
  SNOW_ALT: 23,
  ICE: 24,
  WATER: 25,
  FROST_ROCK: 26,
  LANTERN: 27,
  SCULPTURE: 28,
  SNOW_BOULDER: 29,
  // 공통
  PORTAL_HOME: 30,
} as const;

export const TILE_COUNT = 31;
export const TILE_SIZE = 16;
