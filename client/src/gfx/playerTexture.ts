// 내 아바타 외형으로 플레이어 텍스처(16×32)를 만든다. 발밑이 텍스처 아래쪽(y=30)에 온다.
import Phaser from 'phaser';
import type { Appearance, Element } from '../api';
import { drawAvatar } from '../ui/avatarArt';

export const PLAYER_WIDTH = 16;
export const PLAYER_HEIGHT = 32;

export function playerTexture(
  scene: Phaser.Scene,
  appearance: Appearance,
  element: Element,
): string {
  const key = `player-${appearance.skin}-${appearance.hair}-${appearance.outfit}-${element}`;
  if (scene.textures.exists(key)) return key;
  const g = scene.make.graphics({}, false);
  drawAvatar(g, PLAYER_WIDTH / 2, 30, appearance, element, 1);
  g.generateTexture(key, PLAYER_WIDTH, PLAYER_HEIGHT);
  g.destroy();
  return key;
}
