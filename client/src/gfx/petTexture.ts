// 펫 도트 그림 (16×16, 발밑 y=14). 오리지널 디자인 — docs/02-세계관.md §4:
// 피코 = 꼬리 끝에 불씨가 달린 여우(성체는 꼬리 3갈래 불꽃), 모찌 = 솜털 새(성체는 얼음 깃 날개).
import Phaser from 'phaser';
import type { PetStage, Species } from '../api';

export const PET_SIZE = 16;

type G = Phaser.GameObjects.Graphics;

function egg(g: G, species: Species): void {
  const spot = species === 'PIKO' ? 0xff8a2a : 0x62c8f4;
  g.fillStyle(0x000000, 0.35).fillRect(4, 13, 8, 2);
  g.fillStyle(0xbfb6a0).fillRect(5, 4, 6, 10).fillRect(4, 6, 8, 7);
  g.fillStyle(0xf4efe0).fillRect(5, 5, 6, 8).fillRect(6, 4, 4, 1);
  g.fillStyle(spot).fillRect(6, 7, 2, 2).fillRect(9, 10, 2, 1).fillRect(8, 5, 1, 1);
  g.fillStyle(0xffffff).fillRect(6, 5, 1, 2);
}

function piko(g: G, adult: boolean): void {
  g.fillStyle(0x000000, 0.35).fillRect(3, 13, 10, 2);
  // 몸통·머리
  g.fillStyle(0xc4521c).fillRect(4, 8, 7, 5).fillRect(8, 5, 5, 4);
  g.fillStyle(0xff8a2a).fillRect(5, 9, 5, 3).fillRect(9, 6, 3, 2);
  g.fillStyle(0xfff0d8).fillRect(10, 8, 2, 1).fillRect(6, 11, 3, 1);
  // 귀
  g.fillStyle(0xc4521c).fillRect(9, 4, 1, 1).fillRect(12, 4, 1, 1);
  // 눈
  g.fillStyle(0x1a1626).fillRect(11, 6, 1, 1);
  // 다리
  g.fillStyle(0x7a2f1a).fillRect(5, 13, 1, 1).fillRect(9, 13, 1, 1);
  // 꼬리 + 불씨 (성체는 3갈래)
  g.fillStyle(0xc4521c).fillRect(2, 8, 2, 2);
  if (adult) {
    g.fillStyle(0xffd27a).fillRect(1, 5, 1, 3).fillRect(0, 7, 1, 2).fillRect(3, 5, 1, 3);
    g.fillStyle(0xff8a2a).fillRect(1, 7, 1, 2).fillRect(2, 6, 1, 2).fillRect(3, 7, 1, 1);
  } else {
    g.fillStyle(0xffd27a).fillRect(1, 6, 2, 2);
    g.fillStyle(0xff8a2a).fillRect(1, 7, 1, 1);
  }
}

function mochi(g: G, adult: boolean): void {
  g.fillStyle(0x000000, 0.35).fillRect(4, 13, 8, 2);
  // 둥근 솜털 몸
  g.fillStyle(0x7ab8d8).fillRect(4, 6, 8, 7).fillRect(5, 5, 6, 1);
  g.fillStyle(0xdcfbff).fillRect(5, 6, 6, 6);
  g.fillStyle(0xffffff).fillRect(6, 7, 2, 2);
  // 눈·부리
  g.fillStyle(0x1a1626).fillRect(7, 8, 1, 1).fillRect(10, 8, 1, 1);
  g.fillStyle(0xf2c14a).fillRect(8, 9, 2, 1);
  // 머리 깃
  g.fillStyle(0x62c8f4).fillRect(8, 4, 1, 1).fillRect(9, 3, 1, 2);
  // 발
  g.fillStyle(0xf2c14a).fillRect(6, 13, 1, 1).fillRect(9, 13, 1, 1);
  // 날개 (성체는 얼음 깃)
  if (adult) {
    g.fillStyle(0x62c8f4).fillRect(1, 6, 3, 4).fillRect(12, 6, 3, 4);
    g.fillStyle(0xdcfbff).fillRect(0, 7, 1, 2).fillRect(15, 7, 1, 2).fillRect(2, 5, 1, 1);
    g.fillStyle(0xdcfbff).fillRect(13, 5, 1, 1);
  } else {
    g.fillStyle(0x9ad8f0).fillRect(3, 8, 1, 3).fillRect(12, 8, 1, 3);
  }
}

/** 텍스처 키를 돌려준다 (한 번만 그린다) */
export function petTexture(scene: Phaser.Scene, species: Species, stage: PetStage): string {
  const key = `pet-${species}-${stage}`;
  if (scene.textures.exists(key)) return key;
  const g = scene.make.graphics({}, false);
  if (stage === 'EGG') egg(g, species);
  else if (species === 'PIKO') piko(g, stage === 'ADULT');
  else mochi(g, stage === 'ADULT');
  g.generateTexture(key, PET_SIZE, PET_SIZE);
  g.destroy();
  return key;
}
