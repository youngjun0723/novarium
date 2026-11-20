import Phaser from 'phaser';
import { GAME_HEIGHT, GAME_WIDTH, integerZoom } from './config';
import { AvatarScene } from './scenes/AvatarScene';
import { BootScene } from './scenes/BootScene';
import { HubScene } from './scenes/HubScene';
import { LoginScene } from './scenes/LoginScene';
import { PracticeScene } from './scenes/PracticeScene';
import { TitleScene } from './scenes/TitleScene';
import { syncOverlay } from './ui/overlay';

const game = new Phaser.Game({
  type: Phaser.AUTO,
  parent: 'game',
  width: GAME_WIDTH,
  height: GAME_HEIGHT,
  backgroundColor: '#0b0a14',
  pixelArt: true,
  roundPixels: true,
  scale: {
    mode: Phaser.Scale.NONE,
    autoCenter: Phaser.Scale.CENTER_BOTH,
    zoom: integerZoom(window.innerWidth, window.innerHeight),
  },
  physics: { default: 'arcade', arcade: { debug: false } },
  scene: [BootScene, TitleScene, LoginScene, AvatarScene, HubScene, PracticeScene],
});

window.addEventListener('resize', () => {
  game.scale.setZoom(integerZoom(window.innerWidth, window.innerHeight));
});
syncOverlay(game);
