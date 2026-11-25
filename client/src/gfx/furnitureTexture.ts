// 기숙사 가구 그림을 코드로 그린다 (외부 그림 파일 없음, 오리지널). 크기는 회전 0도 기준 칸 × 16px.
import Phaser from 'phaser';

const CELL = 16;

type Ctx = CanvasRenderingContext2D;

const FLAG: Readonly<Record<string, readonly [string, string]>> = {
  FLAG_FIRE: ['#ff8a2a', '#ffd27a'],
  FLAG_FROST: ['#62c8f4', '#dcfbff'],
  FLAG_NATURE: ['#7ac74a', '#d8f2a0'],
  FLAG_STORM: ['#b07aff', '#f2e27a'],
};

function draw(ctx: Ctx, code: string, w: number, h: number): void {
  const r = (x: number, y: number, ww: number, hh: number, c: string) => {
    ctx.fillStyle = c;
    ctx.fillRect(x, y, ww, hh);
  };
  const flag = FLAG[code];
  if (flag) {
    r(3, 0, 2, 16, '#8a8a9a');
    r(5, 1, 9, 8, flag[0]);
    r(8, 3, 3, 4, flag[1]);
    r(5, 9, 9, 1, '#00000033');
    return;
  }
  switch (code) {
    case 'BED':
      r(0, 0, w, h, '#6a4a2a');
      r(1, 2, 14, 29, '#e8e4ff');
      r(3, 3, 10, 6, '#ffffff');
      r(1, 13, 14, 18, '#5a6ad8');
      r(1, 13, 14, 2, '#7a8af0');
      return;
    case 'DESK':
      r(0, 2, 32, 9, '#8a5a32');
      r(0, 10, 32, 3, '#6a4a2a');
      r(1, 13, 3, 3, '#4a3420');
      r(28, 13, 3, 3, '#4a3420');
      r(4, 4, 6, 4, '#d84a4a');
      r(18, 4, 8, 5, '#f2e8c8');
      return;
    case 'CHAIR':
      r(3, 1, 10, 4, '#6a4a2a');
      r(3, 6, 10, 8, '#8a5a32');
      r(3, 14, 2, 2, '#4a3420');
      r(11, 14, 2, 2, '#4a3420');
      return;
    case 'BOOKSHELF':
      r(1, 0, 14, 16, '#5a3a22');
      r(2, 1, 12, 4, '#3a2414');
      r(2, 6, 12, 4, '#3a2414');
      r(2, 11, 12, 4, '#3a2414');
      for (const [x, y, c] of [
        [3, 1, '#d84a4a'],
        [6, 1, '#4a8ad8'],
        [9, 1, '#f2d860'],
        [3, 6, '#7ac74a'],
        [7, 6, '#b07aff'],
        [4, 11, '#ff8a2a'],
        [9, 11, '#62c8f4'],
      ] as const) {
        r(x, y, 2, 4, c);
      }
      return;
    case 'PLANT':
      r(4, 10, 8, 6, '#a8582e');
      r(4, 10, 8, 1, '#c8784e');
      r(2, 2, 12, 8, '#3e8a4a');
      r(5, 0, 5, 5, '#5aa864');
      return;
    case 'RUG':
      r(0, 0, 32, 32, '#8a2f4a');
      r(2, 2, 28, 28, '#c84a6a');
      r(14, 6, 4, 20, '#f2d860');
      r(6, 14, 20, 4, '#f2d860');
      return;
    case 'LAMP':
      r(6, 12, 4, 4, '#4a3420');
      r(7, 5, 2, 8, '#8a8a9a');
      r(3, 1, 10, 5, '#f2d860');
      r(5, 2, 6, 3, '#fff2a8');
      return;
    case 'CURTAIN':
      r(2, 1, 12, 11, '#6a4a2a');
      r(3, 2, 10, 9, '#62c8f4');
      r(3, 6, 10, 1, '#6a4a2a');
      r(1, 1, 4, 15, '#a84ad8');
      r(11, 1, 4, 15, '#a84ad8');
      return;
    case 'WARDROBE':
      r(1, 0, 14, 16, '#5a3a22');
      r(2, 1, 6, 14, '#8a5a32');
      r(8, 1, 6, 14, '#7a4e2c');
      r(7, 7, 1, 2, '#f2d860');
      r(9, 7, 1, 2, '#f2d860');
      return;
    case 'CRYSTAL_BALL':
      r(4, 11, 8, 4, '#5a3a22');
      r(4, 2, 8, 9, '#b07aff');
      r(3, 4, 10, 5, '#b07aff');
      r(5, 3, 3, 3, '#f2e8ff');
      return;
    case 'STAR_MOBILE':
      r(7, 0, 2, 5, '#c8c8d8');
      r(2, 5, 12, 1, '#c8c8d8');
      r(2, 7, 3, 3, '#f2d860');
      r(11, 7, 3, 3, '#f2d860');
      r(6, 10, 4, 4, '#ffe88a');
      return;
    case 'SOFA':
      r(0, 0, 32, 6, '#3a5ac8');
      r(0, 6, 32, 8, '#6a8af0');
      r(0, 2, 4, 12, '#3a5ac8');
      r(28, 2, 4, 12, '#3a5ac8');
      r(15, 7, 2, 6, '#5a7ae0');
      r(2, 14, 2, 2, '#2a3a8a');
      r(28, 14, 2, 2, '#2a3a8a');
      return;
    default:
      r(1, 1, w - 2, h - 2, '#8a7a9a');
      r(2, 2, w - 4, 2, '#b0a0c0');
  }
}

/** 가구 텍스처 키 (처음이면 그린다) */
export function furnitureTexture(
  scene: Phaser.Scene,
  code: string,
  width: number,
  height: number,
): string {
  const key = `furniture-${code}`;
  if (scene.textures.exists(key)) return key;
  const w = width * CELL;
  const h = height * CELL;
  const texture = scene.textures.createCanvas(key, w, h);
  if (!texture) throw new Error('가구 텍스처를 만들 수 없습니다');
  draw(texture.getContext(), code, w, h);
  texture.refresh();
  return key;
}
