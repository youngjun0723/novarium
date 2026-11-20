import Phaser from 'phaser';

/** 시작 씬. 지금은 바로 연습장으로 넘어간다 (M2-3에서 타이틀·로그인으로 바뀐다). */
export class BootScene extends Phaser.Scene {
  constructor() {
    super('Boot');
  }

  create(): void {
    this.scene.start('Practice');
  }
}
