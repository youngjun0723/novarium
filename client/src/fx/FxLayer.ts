import Phaser from 'phaser';
import { clearFrame, composite, createFrame, createFx } from 'pixelfx';
import type { Frame, Fx, FxLayerName, FxModule, FxOptions } from 'pixelfx';

/** 화면 한 장(back 또는 front): pixelfx 프레임 → ImageData → Phaser CanvasTexture. */
class FxSurface {
  readonly frame: Frame;
  private readonly image: ImageData;
  private readonly texture: Phaser.Textures.CanvasTexture;
  private readonly ctx: CanvasRenderingContext2D;
  readonly sprite: Phaser.GameObjects.Image;
  private dirty = false;

  constructor(scene: Phaser.Scene, key: string, width: number, height: number, depth: number) {
    this.frame = createFrame(width, height);
    this.image = new ImageData(width, height);
    if (scene.textures.exists(key)) scene.textures.remove(key);
    const texture = scene.textures.createCanvas(key, width, height);
    if (!texture) throw new Error(`FxLayer: 캔버스 텍스처 생성 실패 (${key})`);
    this.texture = texture;
    this.ctx = texture.getContext();
    this.sprite = scene.add.image(0, 0, key).setOrigin(0, 0).setDepth(depth).setScrollFactor(0);
  }

  begin(): void {
    clearFrame(this.frame);
  }

  /** 프레임 내용을 텍스처로 올린다. 이전에도 비어 있었고 지금도 비었으면 건너뛴다. */
  flush(hasContent: boolean): void {
    if (!hasContent && !this.dirty) return;
    composite(this.frame, this.image.data, null);
    this.ctx.putImageData(this.image, 0, 0);
    this.texture.refresh();
    this.dirty = hasContent;
  }

  destroy(key: string, scene: Phaser.Scene): void {
    this.sprite.destroy();
    scene.textures.remove(key);
  }
}

export interface FxLayerConfig {
  width: number;
  height: number;
  /** 뒤 레이어(캐릭터 아래) depth. 앞 레이어는 frontDepth. */
  backDepth?: number;
  frontDepth?: number;
}

/**
 * pixelfx 이펙트를 Phaser 씬에 올리는 계층 (docs/04-기술설계.md §3).
 * 씬마다 하나 만들고, 씬 update에서 `update(delta)`를 부른다. 끝난 이펙트는 자동으로 제거된다.
 */
export class FxLayer {
  private readonly active: Fx[] = [];
  private readonly back: FxSurface;
  private readonly front: FxSurface;
  private readonly keys: Record<FxLayerName, string>;
  private static nextId = 0;

  private readonly scene: Phaser.Scene;

  constructor(scene: Phaser.Scene, config: FxLayerConfig) {
    this.scene = scene;
    const id = FxLayer.nextId++;
    this.keys = { back: `fx-back-${id}`, front: `fx-front-${id}` };
    const { width, height, backDepth = -10, frontDepth = 1000 } = config;
    this.back = new FxSurface(scene, this.keys.back, width, height, backDepth);
    this.front = new FxSurface(scene, this.keys.front, width, height, frontDepth);
    scene.events.once(Phaser.Scenes.Events.SHUTDOWN, () => this.destroy());
  }

  /** 이펙트 하나를 (x, y)에 재생한다. 반환값의 stop()으로 루프 이펙트를 끝낼 수 있다. */
  spawn(effect: FxModule, options: FxOptions = {}): Fx {
    const fx = createFx(effect, options);
    this.active.push(fx);
    return fx;
  }

  get count(): number {
    return this.active.length;
  }

  /** @param deltaMs Phaser가 넘겨 주는 프레임 간격(ms) */
  update(deltaMs: number): void {
    // 탭 전환 등으로 생긴 큰 간격은 잘라서 이펙트가 한 번에 건너뛰지 않게 한다
    const dt = Math.min(deltaMs, 100) / 1000;
    for (const fx of this.active) fx.update(dt);
    for (let i = this.active.length - 1; i >= 0; i--) {
      if (this.active[i].done()) this.active.splice(i, 1);
    }

    const hasContent = this.active.length > 0;
    this.back.begin();
    this.front.begin();
    for (const fx of this.active) {
      fx.draw(this.back.frame, 'back');
      fx.draw(this.front.frame, 'front');
    }
    this.back.flush(hasContent);
    this.front.flush(hasContent);
  }

  destroy(): void {
    this.active.length = 0;
    this.back.destroy(this.keys.back, this.scene);
    this.front.destroy(this.keys.front, this.scene);
  }
}
