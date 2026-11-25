// 월드 타일셋(본관·마을)을 코드로 그린다 (외부 그림 파일 없음, 오리지널). 순서는 src/world/tiles.ts의 Tile과 같다.
import Phaser from 'phaser';
import { TILE_COUNT, TILE_SIZE, Tile } from '../world/tiles';

export const TILESET_KEY = 'tiles-world';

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

/** 온실 쉼터 유리문: 벽 안의 연두빛 유리창과 덩굴 (docs/02 §2 '따뜻한 유리 온실') */
function greenhouseDoor(ctx: Ctx, ox: number) {
  wall(ctx, ox);
  rect(ctx, ox, 3, 2, 10, 14, '#2a4a2e');
  rect(ctx, ox, 4, 3, 8, 13, '#9fe0b0');
  rect(ctx, ox, 4, 3, 3, 13, '#c8f2d2');
  rect(ctx, ox, 7, 3, 1, 13, '#4a7a52');
  rect(ctx, ox, 4, 9, 8, 1, '#4a7a52');
  rect(ctx, ox, 9, 5, 2, 2, '#5aa864');
  rect(ctx, ox, 5, 11, 2, 2, '#5aa864');
  rect(ctx, ox, 10, 13, 2, 3, '#3e8a4a');
  rect(ctx, ox, 2, 2, 1, 14, '#6a6498');
  rect(ctx, ox, 13, 2, 1, 14, '#6a6498');
}

function podium(ctx: Ctx, ox: number) {
  carpet(ctx, ox);
  rect(ctx, ox, 1, 4, 14, 11, '#6a4a2a');
  rect(ctx, ox, 1, 4, 14, 2, '#8a6a3a');
  rect(ctx, ox, 1, 14, 14, 2, '#3a2a1a');
}

/** 퀘스트 게시판. 오른쪽 위 모서리에 게시판 부엉이 '노트'가 앉아 있다 (docs/02) */
function board(ctx: Ctx, ox: number) {
  floor(ctx, ox, true);
  rect(ctx, ox, 1, 2, 14, 10, '#6a4a2a');
  rect(ctx, ox, 2, 3, 12, 8, '#d8cfa8');
  rect(ctx, ox, 3, 4, 5, 3, '#f2e8c8');
  rect(ctx, ox, 3, 8, 6, 2, '#e8dcb0');
  rect(ctx, ox, 3, 12, 2, 4, '#4a3420');
  rect(ctx, ox, 11, 12, 2, 4, '#4a3420');
  // 노트: 귀깃·몸통·배·눈·부리·발
  rect(ctx, ox, 10, 0, 1, 1, '#7a5a3a');
  rect(ctx, ox, 14, 0, 1, 1, '#7a5a3a');
  rect(ctx, ox, 10, 1, 5, 6, '#7a5a3a');
  rect(ctx, ox, 11, 4, 3, 2, '#c8b08a');
  rect(ctx, ox, 11, 2, 1, 1, '#f2d860');
  rect(ctx, ox, 13, 2, 1, 1, '#f2d860');
  rect(ctx, ox, 12, 3, 1, 1, '#e89a3a');
  rect(ctx, ox, 11, 7, 1, 1, '#e89a3a');
  rect(ctx, ox, 13, 7, 1, 1, '#e89a3a');
}

// ---- 잿불 언덕 ----
function emberGround(ctx: Ctx, ox: number, alt: boolean) {
  rect(ctx, ox, 0, 0, S, S, alt ? '#3a2220' : '#33201e');
  rect(ctx, ox, 3, 4, 2, 1, '#4a2a22');
  rect(ctx, ox, 10, 11, 3, 1, '#2a1816');
  if (alt) rect(ctx, ox, 8, 6, 1, 1, '#ff8a2a'); // 식은 불씨
}

function emberRock(ctx: Ctx, ox: number) {
  rect(ctx, ox, 0, 0, S, S, '#1f1414');
  rect(ctx, ox, 1, 2, 7, 5, '#2e1c1a');
  rect(ctx, ox, 8, 8, 7, 6, '#2a1818');
  rect(ctx, ox, 1, 2, 7, 1, '#3e2622');
  rect(ctx, ox, 8, 8, 7, 1, '#3a2220');
}

function lava(ctx: Ctx, ox: number) {
  rect(ctx, ox, 0, 0, S, S, '#a8301a');
  rect(ctx, ox, 0, 3, S, 3, '#e0561e');
  rect(ctx, ox, 2, 4, 5, 1, '#ffc46a');
  rect(ctx, ox, 0, 10, S, 2, '#e0561e');
  rect(ctx, ox, 9, 10, 4, 1, '#ffc46a');
}

function anvil(ctx: Ctx, ox: number) {
  emberGround(ctx, ox, false);
  rect(ctx, ox, 2, 5, 12, 3, '#4a4a52');
  rect(ctx, ox, 2, 5, 12, 1, '#6a6a76');
  rect(ctx, ox, 5, 8, 6, 3, '#3a3a42');
  rect(ctx, ox, 3, 11, 10, 3, '#2e2e36');
}

function boulder(
  ctx: Ctx,
  ox: number,
  base: (c: Ctx, o: number) => void,
  colors: readonly string[],
) {
  base(ctx, ox);
  rect(ctx, ox, 2, 5, 12, 9, colors[0]);
  rect(ctx, ox, 3, 4, 9, 2, colors[1]);
  rect(ctx, ox, 3, 6, 4, 3, colors[2]);
  rect(ctx, ox, 2, 13, 12, 1, '#00000055');
}

function torchStand(ctx: Ctx, ox: number) {
  emberGround(ctx, ox, false);
  rect(ctx, ox, 7, 4, 2, 11, '#2a1a12');
  rect(ctx, ox, 5, 14, 6, 2, '#1a100c');
}

// ---- 서리호수 ----
function snow(ctx: Ctx, ox: number, alt: boolean) {
  rect(ctx, ox, 0, 0, S, S, alt ? '#cfe2f0' : '#dbeaf5');
  rect(ctx, ox, 4, 6, 2, 1, '#ffffff');
  rect(ctx, ox, 11, 12, 2, 1, '#b8d0e4');
}

function ice(ctx: Ctx, ox: number) {
  rect(ctx, ox, 0, 0, S, S, '#8fc8e8');
  rect(ctx, ox, 0, 0, S, 1, '#a8d8f0');
  rect(ctx, ox, 2, 3, 6, 1, '#d8f2ff');
  rect(ctx, ox, 9, 9, 4, 1, '#c0e6f8');
  rect(ctx, ox, 12, 2, 1, 5, '#7ab4d8');
}

function water(ctx: Ctx, ox: number) {
  rect(ctx, ox, 0, 0, S, S, '#1f4a7a');
  rect(ctx, ox, 2, 5, 5, 1, '#3a78b0');
  rect(ctx, ox, 9, 11, 5, 1, '#3a78b0');
}

function frostRock(ctx: Ctx, ox: number) {
  rect(ctx, ox, 0, 0, S, S, '#3a4a5e');
  rect(ctx, ox, 1, 2, 7, 5, '#4a5e76');
  rect(ctx, ox, 8, 8, 7, 6, '#44566c');
  rect(ctx, ox, 0, 0, S, 2, '#e8f2fa'); // 눈 덮인 윗면
  rect(ctx, ox, 1, 2, 5, 1, '#e8f2fa');
}

function lantern(ctx: Ctx, ox: number) {
  snow(ctx, ox, false);
  rect(ctx, ox, 7, 6, 2, 9, '#2a2a3a');
  rect(ctx, ox, 4, 1, 8, 6, '#3a3a52');
  rect(ctx, ox, 5, 2, 6, 4, '#ffd27a');
  rect(ctx, ox, 6, 3, 4, 2, '#fff2c8');
}

function sculpture(ctx: Ctx, ox: number) {
  snow(ctx, ox, false);
  rect(ctx, ox, 4, 12, 8, 3, '#8fa8c0');
  rect(ctx, ox, 6, 3, 4, 9, '#bfe8ff');
  rect(ctx, ox, 4, 5, 2, 4, '#a8dcf8');
  rect(ctx, ox, 10, 4, 2, 3, '#a8dcf8');
  rect(ctx, ox, 7, 1, 2, 2, '#e8f8ff');
}

// ---- 공통: 본관으로 돌아가는 문 ----
function portalHome(ctx: Ctx, ox: number) {
  rect(ctx, ox, 0, 0, S, S, '#1d1a30');
  rect(ctx, ox, 2, 1, 12, 15, '#0e0c1a');
  rect(ctx, ox, 3, 2, 10, 14, '#5a3b9a');
  rect(ctx, ox, 5, 4, 6, 12, '#8a7cff');
  rect(ctx, ox, 7, 6, 2, 2, '#e8e4ff');
}

/** 나무 기둥 + 화살표 판자 (west면 화살표가 왼쪽) */
function signpost(ctx: Ctx, ox: number, base: (c: Ctx, o: number) => void, west = false) {
  base(ctx, ox);
  rect(ctx, ox, 7, 6, 2, 10, '#5a3a22');
  rect(ctx, ox, 7, 6, 1, 10, '#7a5232');
  rect(ctx, ox, 2, 3, 12, 5, '#8a6038');
  rect(ctx, ox, 2, 3, 12, 1, '#a87a4a');
  rect(ctx, ox, 2, 7, 12, 1, '#5a3a22');
  // 화살표
  rect(ctx, ox, 4, 5, 8, 1, '#f2e2c0');
  rect(ctx, ox, west ? 5 : 10, 4, 1, 3, '#f2e2c0');
  rect(ctx, ox, west ? 4 : 11, 5, 1, 1, '#f2e2c0');
}

/** 본관 동쪽 벽 ↔ 기숙사 별채를 잇는 나무 아치문 (밟으면 이동) */
function dormArch(ctx: Ctx, ox: number) {
  wall(ctx, ox);
  rect(ctx, ox, 3, 3, 10, 13, '#4a3020');
  rect(ctx, ox, 4, 2, 8, 1, '#4a3020');
  rect(ctx, ox, 4, 4, 8, 12, '#2a1c14');
  rect(ctx, ox, 5, 5, 6, 11, '#3a2618');
  rect(ctx, ox, 7, 6, 2, 2, '#f2d860');
  rect(ctx, ox, 2, 3, 1, 13, '#8a5a32');
  rect(ctx, ox, 13, 3, 1, 13, '#8a5a32');
}

/** 기숙사 학생 방 문 (닫힌 나무 문 + 별 문패) */
function roomDoor(ctx: Ctx, ox: number) {
  wall(ctx, ox);
  rect(ctx, ox, 3, 3, 10, 13, '#5a3a22');
  rect(ctx, ox, 4, 4, 8, 12, '#8a5a32');
  rect(ctx, ox, 4, 9, 8, 1, '#6a4a2a');
  rect(ctx, ox, 6, 5, 4, 3, '#f2d860');
  rect(ctx, ox, 7, 6, 2, 1, '#8a5a32');
  rect(ctx, ox, 10, 11, 1, 2, '#f2d860');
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
  greenhouseDoor(ctx, at(Tile.GREENHOUSE_DOOR));
  dormArch(ctx, at(Tile.DORM_ARCH));
  roomDoor(ctx, at(Tile.ROOM_DOOR));

  emberGround(ctx, at(Tile.EMBER_GROUND), false);
  emberGround(ctx, at(Tile.EMBER_GROUND_ALT), true);
  emberRock(ctx, at(Tile.EMBER_ROCK));
  lava(ctx, at(Tile.LAVA));
  anvil(ctx, at(Tile.ANVIL));
  boulder(ctx, at(Tile.BOULDER), (c, o) => emberGround(c, o, false), [
    '#3a2a28',
    '#4e3a36',
    '#5e4642',
  ]);
  torchStand(ctx, at(Tile.TORCH_STAND));

  snow(ctx, at(Tile.SNOW), false);
  snow(ctx, at(Tile.SNOW_ALT), true);
  ice(ctx, at(Tile.ICE));
  water(ctx, at(Tile.WATER));
  frostRock(ctx, at(Tile.FROST_ROCK));
  lantern(ctx, at(Tile.LANTERN));
  sculpture(ctx, at(Tile.SCULPTURE));
  boulder(ctx, at(Tile.SNOW_BOULDER), (c, o) => snow(c, o, false), [
    '#6a7e96',
    '#e8f2fa',
    '#8aa0b8',
  ]);

  portalHome(ctx, at(Tile.PORTAL_HOME));
  signpost(ctx, at(Tile.SIGNPOST_EMBER), (c, o) => emberGround(c, o, false));
  signpost(ctx, at(Tile.SIGNPOST_FROST), (c, o) => snow(c, o, false));
  signpost(ctx, at(Tile.SIGNPOST_EMBER_W), (c, o) => emberGround(c, o, false), true);
  signpost(ctx, at(Tile.SIGNPOST_FROST_W), (c, o) => snow(c, o, false), true);

  texture.refresh();
  return TILESET_KEY;
}
