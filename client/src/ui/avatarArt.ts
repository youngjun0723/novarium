// 임시 아바타 그림: 사각형으로 그린 꼬마 마법사 (16×24px). 스프라이트가 생기면 교체한다.
// 외형 값(skin/hair/outfit 0~7)은 아래 팔레트의 인덱스다.
import Phaser from 'phaser';
import type { Appearance, Element } from '../api';

export const PALETTE_SIZE = 8;

const SKIN = [0xf6d7b8, 0xeac09b, 0xd9a47a, 0xc08a5e, 0x9c6a45, 0x7a4f33, 0xf2c6c2, 0xd8e4f0];
const HAIR = [0x2b2233, 0x5a3a24, 0x9a5b2e, 0xd9a441, 0xe8e0d0, 0x9a3b4a, 0x3c5a9a, 0x5a9a6a];
const OUTFIT = [0x3b3a7a, 0x7a2f3a, 0x2f6a5a, 0x5a3b7a, 0x6a5a2f, 0x2f4a7a, 0x4a4a52, 0x8a6aa8];
const ELEMENT_TRIM: Record<Element, number> = {
  FIRE: 0xff8a2a,
  FROST: 0x9fe6ff,
  NATURE: 0x9ad85a,
  STORM: 0xd8c84a,
};

/**
 * (x, y) = 발밑 가운데. scale은 정수배 (미리보기용 확대).
 */
export function drawAvatar(
  g: Phaser.GameObjects.Graphics,
  x: number,
  y: number,
  appearance: Appearance,
  element: Element,
  scale = 1,
): void {
  const px = (rx: number, ry: number, w: number, h: number, color: number) => {
    g.fillStyle(color).fillRect(x + rx * scale, y + ry * scale, w * scale, h * scale);
  };
  const skin = SKIN[appearance.skin % PALETTE_SIZE];
  const hair = HAIR[appearance.hair % PALETTE_SIZE];
  const robe = OUTFIT[appearance.outfit % PALETTE_SIZE];
  const trim = ELEMENT_TRIM[element];

  px(-5, 0, 10, 1, 0x000000); // 그림자 자리
  px(-5, -12, 10, 12, robe); // 로브
  px(-5, -2, 10, 1, trim); // 밑단
  px(-1, -12, 2, 10, trim); // 앞섶
  px(-7, -11, 2, 6, robe); // 팔
  px(5, -11, 2, 6, robe);
  px(-7, -5, 2, 2, skin); // 손
  px(5, -5, 2, 2, skin);
  px(-4, -20, 8, 8, skin); // 얼굴
  px(-2, -17, 1, 2, 0x1a1420); // 눈
  px(1, -17, 1, 2, 0x1a1420);
  px(-5, -22, 10, 3, hair); // 앞머리
  px(-5, -19, 2, 5, hair); // 옆머리
  px(3, -19, 2, 5, hair);
  px(-6, -23, 12, 2, robe); // 모자 챙
  px(-3, -27, 6, 4, robe); // 모자
  px(-1, -29, 2, 2, trim); // 모자 끝 원소 장식
}
