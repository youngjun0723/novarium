// 들판을 돌아다니는 몬스터 심볼(16×16)을 원소 색으로 그린다. 실제 몬스터 종류는 전투가 시작돼야 안다 (오리지널 그림).
import Phaser from 'phaser';
import type { Element } from '../api';

export const SYMBOL_SIZE = 16;

const COLORS: Record<Element, { dark: number; body: number; light: number }> = {
  FIRE: { dark: 0x7a2f1a, body: 0xff8a2a, light: 0xffd27a },
  FROST: { dark: 0x1f4a7a, body: 0x62c8f4, light: 0xdcfbff },
  NATURE: { dark: 0x2f5a24, body: 0x7ac74a, light: 0xd8f2a0 },
  STORM: { dark: 0x4a2f7a, body: 0xb07aff, light: 0xf2e27a },
};

/** 발밑이 텍스처 아래쪽(y=14)에 오는 둥근 몬스터 실루엣 */
export function symbolTexture(scene: Phaser.Scene, element: Element): string {
  const key = `symbol-${element}`;
  if (scene.textures.exists(key)) return key;
  const c = COLORS[element];
  const g = scene.make.graphics({}, false);
  // 그림자
  g.fillStyle(0x000000, 0.35).fillRect(3, 13, 10, 2);
  // 몸통 (외곽 → 안쪽)
  g.fillStyle(c.dark).fillRect(3, 5, 10, 9).fillRect(4, 4, 8, 1).fillRect(5, 3, 6, 1);
  g.fillStyle(c.body).fillRect(4, 5, 8, 8).fillRect(5, 4, 6, 1);
  g.fillStyle(c.light).fillRect(5, 5, 2, 2);
  // 뿔·귀
  g.fillStyle(c.dark).fillRect(4, 2, 1, 2).fillRect(11, 2, 1, 2);
  // 눈
  g.fillStyle(0x1a1626).fillRect(6, 8, 1, 2).fillRect(9, 8, 1, 2);
  g.fillStyle(0xffffff).fillRect(6, 8, 1, 1).fillRect(9, 8, 1, 1);
  g.generateTexture(key, SYMBOL_SIZE, SYMBOL_SIZE);
  g.destroy();
  return key;
}
