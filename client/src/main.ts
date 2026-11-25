import Phaser from 'phaser';
import { GAME_HEIGHT, GAME_WIDTH, integerZoom } from './config';
import { AvatarScene } from './scenes/AvatarScene';
import { BattleScene } from './scenes/BattleScene';
import { LessonScene } from './scenes/LessonScene';
import { BootScene } from './scenes/BootScene';
import { DormScene } from './scenes/DormScene';
import { TransitionScene } from './scenes/TransitionScene';
import { WorldScene } from './scenes/WorldScene';
import { LoginScene } from './scenes/LoginScene';
import { NurseryScene } from './scenes/NurseryScene';
import { PracticeScene } from './scenes/PracticeScene';
import { RestScene } from './scenes/RestScene';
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
  // TransitionScene은 맨 뒤(=맨 위에 그려짐)에 두고 계속 띄워 둔다
  scene: [
    BootScene,
    TitleScene,
    LoginScene,
    AvatarScene,
    WorldScene,
    PracticeScene,
    BattleScene,
    LessonScene,
    NurseryScene,
    RestScene,
    DormScene,
    TransitionScene,
  ],
});

window.addEventListener('resize', () => {
  game.scale.setZoom(integerZoom(window.innerWidth, window.innerHeight));
});
syncOverlay(game);

// 개발 서버에서만: 브라우저 콘솔·자동 확인에서 씬을 직접 다룰 수 있게 (배포 빌드에는 들어가지 않는다)
if (import.meta.env.DEV) Object.assign(window, { game });
