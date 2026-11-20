import Phaser from 'phaser';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';

/** 빈 시작 씬. 내부 해상도와 정수배 확대를 눈으로 확인하기 위한 격자와 테두리만 그린다. */
export class BootScene extends Phaser.Scene {
  constructor() {
    super('Boot');
  }

  create(): void {
    const g = this.add.graphics();
    g.lineStyle(1, 0x2a2840);
    for (let x = 0; x <= GAME_WIDTH; x += 16) g.lineBetween(x + 0.5, 0, x + 0.5, GAME_HEIGHT);
    for (let y = 0; y <= GAME_HEIGHT; y += 16) g.lineBetween(0, y + 0.5, GAME_WIDTH, y + 0.5);
    g.lineStyle(1, 0x8a7cff);
    g.strokeRect(0.5, 0.5, GAME_WIDTH - 1, GAME_HEIGHT - 1);

    this.add
      .text(GAME_WIDTH / 2, GAME_HEIGHT / 2, 'NOVARIUM 320x180', {
        fontFamily: 'monospace',
        fontSize: '8px',
        color: '#e8e4ff',
      })
      .setOrigin(0.5)
      .setResolution(1);
  }
}
