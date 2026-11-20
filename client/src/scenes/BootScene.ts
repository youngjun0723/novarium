import Phaser from 'phaser';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { SPELL_FX } from '../fx/presets';
import { FxLayer } from '../fx/FxLayer';

/**
 * 시작 씬. 지금은 FxLayer 연결 확인용(M1-1 스파이크):
 * 클릭한 곳(발밑 기준)에 frost-nova를 재생하고, 재생 중인 이펙트 수와 fps를 표시한다.
 */
export class BootScene extends Phaser.Scene {
  private fx!: FxLayer;
  private hud!: Phaser.GameObjects.Text;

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

    this.fx = new FxLayer(this, { width: GAME_WIDTH, height: GAME_HEIGHT });

    this.hud = this.add
      .text(4, 4, '', { fontFamily: 'monospace', fontSize: '8px', color: '#e8e4ff' })
      .setResolution(1)
      .setDepth(2000);

    this.input.on(Phaser.Input.Events.POINTER_DOWN, (pointer: Phaser.Input.Pointer) => {
      this.fx.spawn(SPELL_FX.FROST_3.effect, {
        x: Math.round(pointer.worldX),
        y: Math.round(pointer.worldY),
      });
    });
  }

  update(_time: number, delta: number): void {
    this.fx.update(delta);
    this.hud.setText(
      `click: frost-nova  fx:${this.fx.count}  fps:${Math.round(this.game.loop.actualFps)}`,
    );
  }
}
