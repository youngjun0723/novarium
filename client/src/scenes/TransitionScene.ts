import Phaser from 'phaser';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { TRANSITION } from '../fx/ambient';
import { FxLayer } from '../fx/FxLayer';

/**
 * 장소 이동 전환. 다른 씬이 바뀌어도 계속 맨 위에 떠 있으면서 iris를 재생하고,
 * 화면이 완전히 닫힌 순간에 콜백(보통 다음 맵 시작)을 부른다. 열리는 연출은 새 맵 위에서 이어진다.
 */
export class TransitionScene extends Phaser.Scene {
  private fx!: FxLayer;
  private elapsed = 0;
  private onShut: (() => void) | null = null;
  private playing = false;

  constructor() {
    super('Transition');
  }

  create(): void {
    this.fx = new FxLayer(this, { width: GAME_WIDTH, height: GAME_HEIGHT, fixed: true });
  }

  get busy(): boolean {
    return this.playing;
  }

  /** @param focus 원이 닫히는 화면 좌표 (보통 플레이어 위치) */
  play(focus: { x: number; y: number }, onShut: () => void): boolean {
    if (this.playing) return false;
    this.playing = true;
    this.elapsed = 0;
    this.onShut = onShut;
    this.scene.bringToTop();
    this.fx.spawn(TRANSITION.effect, { focus: [Math.round(focus.x), Math.round(focus.y)] });
    return true;
  }

  update(_time: number, delta: number): void {
    this.fx.update(delta);
    if (!this.playing) return;
    this.elapsed += Math.min(delta, 100) / 1000;
    if (this.onShut && this.elapsed >= TRANSITION.shutAt) {
      const callback = this.onShut;
      this.onShut = null;
      callback();
    }
    if (this.fx.count === 0) this.playing = false;
  }
}
