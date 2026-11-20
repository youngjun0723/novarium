// 본관 타일셋을 코드로 그린다 (외부 그림 파일 없음, 오리지널). 순서는 src/world/tiles.ts의 Tile과 같다.
import Phaser from 'phaser';
import { TILE_COUNT, TILE_SIZE, Tile } from '../world/tiles';

export const TILESET_KEY = 'tiles-hub';

type Ctx = CanvasRenderingContext2D;
const S = TILE_SIZE;

const ELEMENT = {
  fire: ['#7a2f1a', '#ff8a2a', '#ffd27a'],
  frost: ['#1f4a7a', '#62c8f4', '#dcfbff'],
  nature: ['#2f5a24', '#7ac74a', '#d8f2a0'],
  storm: ['#4a2f7a', '#b07aff', '#f2e27a'],
} as const;

function rect(ctx: Ctx, ox: number, x: number, y: number, w: number, h: number, color: string) {
  ctx.fillStyle = color;
  ctx.fillRect(ox + x, y, w, h);
}

function floor(ctx: Ctx, ox: number, alt: boolean) {
  rect(ctx, ox, 0, 0, S, S, alt ? '#2e2a48' : '#332f50');
  rect(ctx, ox, 0, 0, S, 1, '#3c3760');
  rect(ctx, ox, 0, 0, 1, S, '#3c3760');
  rect(ctx, ox, 5, 9, 2, 1, '#29253f');
}

function wall(ctx: Ctx, ox: number) {
  rect(ctx, ox, 0, 0, S, S, '#1d1a30');
  for (let row = 0; row < 4; row++) {
    const y = row * 4;
    rect(ctx, ox, 0, y + 3, S, 1, '#141225');
    const shift = row % 2 ? 4 : 0;
    rect(ctx, ox, shift, y, 1, 3, '#141225');
    rect(ctx, ox, shift + 8, y, 1, 3, '#141225');
  }
  rect(ctx, ox, 0, 0, S, 1, '#2a2645');
}

function pillar(ctx: Ctx, ox: number) {
  floor(ctx, ox, false);
  rect(ctx, ox, 3, 1, 10, 15, '#5a5480');
  rect(ctx, ox, 3, 1, 3, 15, '#6e6898');
  rect(ctx, ox, 11, 1, 2, 15, '#433e66');
  rect(ctx, ox, 2, 0, 12, 2, '#7a74a8');
  rect(ctx, ox, 2, 14, 12, 2, '#433e66');
}

function carpet(ctx: Ctx, ox: number) {
  rect(ctx, ox, 0, 0, S, S, '#3b2a5a');
  rect(ctx, ox, 0, 0, S, 1, '#4a3670');
  rect(ctx, ox, 7, 7, 2, 2, '#5a4588');
}

function emblem(ctx: Ctx, ox: number, colors: readonly string[]) {
  carpet(ctx, ox);
  rect(ctx, ox, 2, 2, 12, 12, colors[0]);
  rect(ctx, ox, 4, 4, 8, 8, colors[1]);
  rect(ctx, ox, 7, 3, 2, 10, colors[2]);
  rect(ctx, ox, 3, 7, 10, 2, colors[2]);
}

function door(ctx: Ctx, ox: number, colors: readonly string[], sealed: boolean) {
  wall(ctx, ox);
  rect(ctx, ox, 3, 2, 10, 14, '#0e0c1a');
  rect(ctx, ox, 4, 1, 8, 1, '#0e0c1a');
  if (sealed) {
    rect(ctx, ox, 4, 3, 8, 13, '#2a2638');
    rect(ctx, ox, 3, 8, 10, 2, '#6a6480');
    rect(ctx, ox, 7, 7, 2, 4, colors[0]);
  } else {
    rect(ctx, ox, 4, 3, 8, 13, colors[0]);
    rect(ctx, ox, 5, 5, 6, 11, colors[1]);
    rect(ctx, ox, 7, 7, 2, 2, colors[2]);
  }
  rect(ctx, ox, 2, 2, 1, 14, '#6a6498');
  rect(ctx, ox, 13, 2, 1, 14, '#6a6498');
}

function podium(ctx: Ctx, ox: number) {
  carpet(ctx, ox);
  rect(ctx, ox, 1, 4, 14, 11, '#6a4a2a');
  rect(ctx, ox, 1, 4, 14, 2, '#8a6a3a');
  rect(ctx, ox, 1, 14, 14, 2, '#3a2a1a');
}

function board(ctx: Ctx, ox: number) {
  floor(ctx, ox, true);
  rect(ctx, ox, 1, 2, 14, 10, '#6a4a2a');
  rect(ctx, ox, 2, 3, 12, 8, '#d8cfa8');
  rect(ctx, ox, 3, 4, 5, 3, '#f2e8c8');
  rect(ctx, ox, 9, 5, 4, 4, '#e8dcb0');
  rect(ctx, ox, 3, 12, 2, 4, '#4a3420');
  rect(ctx, ox, 11, 12, 2, 4, '#4a3420');
}

/** 타일셋 텍스처를 한 번 만들어 둔다 (가로로 TILE_COUNT칸) */
export function ensureTileset(scene: Phaser.Scene): string {
  if (scene.textures.exists(TILESET_KEY)) return TILESET_KEY;
  const texture = scene.textures.createCanvas(TILESET_KEY, S * TILE_COUNT, S);
  if (!texture) throw new Error('타일셋 텍스처를 만들 수 없습니다');
  const ctx = texture.getContext();
  const at = (tile: number) => tile * S;

  floor(ctx, at(Tile.FLOOR), false);
  floor(ctx, at(Tile.FLOOR_ALT), true);
  wall(ctx, at(Tile.WALL));
  pillar(ctx, at(Tile.PILLAR));
  carpet(ctx, at(Tile.CARPET));
  emblem(ctx, at(Tile.EMBLEM_FIRE), ELEMENT.fire);
  emblem(ctx, at(Tile.EMBLEM_FROST), ELEMENT.frost);
  emblem(ctx, at(Tile.EMBLEM_NATURE), ELEMENT.nature);
  emblem(ctx, at(Tile.EMBLEM_STORM), ELEMENT.storm);
  door(ctx, at(Tile.DOOR_FIRE), ELEMENT.fire, false);
  door(ctx, at(Tile.DOOR_FROST), ELEMENT.frost, false);
  door(ctx, at(Tile.DOOR_NATURE_SEALED), ELEMENT.nature, true);
  door(ctx, at(Tile.DOOR_STORM_SEALED), ELEMENT.storm, true);
  podium(ctx, at(Tile.PODIUM));
  board(ctx, at(Tile.BOARD));

  texture.refresh();
  return TILESET_KEY;
}
