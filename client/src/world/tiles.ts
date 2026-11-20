// 타일셋 안의 타일 번호. 그림은 src/gfx/tileset.ts가 같은 순서로 그린다.
export const Tile = {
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
} as const;

export const TILE_COUNT = 15;
export const TILE_SIZE = 16;
