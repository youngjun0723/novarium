import Phaser from 'phaser';
import { GAME_HEIGHT, GAME_WIDTH, integerZoom } from './config';
import { BootScene } from './scenes/BootScene';
import { PracticeScene } from './scenes/PracticeScene';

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
  scene: [BootScene, PracticeScene],
});

window.addEventListener('resize', () => {
  game.scale.setZoom(integerZoom(window.innerWidth, window.innerHeight));
});
