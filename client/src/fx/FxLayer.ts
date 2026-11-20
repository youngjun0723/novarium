import Phaser from 'phaser';
import { clearFrame, composite, createAct, createFrame, createFx } from 'pixelfx';
import type { Act, Frame, Fx, FxLayerName, FxModule, FxOptions } from 'pixelfx';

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
    this.sprite = scene.add.image(0, 0, key).setOrigin(0, 0).setDepth(depth);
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
  /** 월드 레이어면 맵 전체 크기, 화면 레이어면 화면 크기 */
  width: number;
  height: number;
  /** 뒤 레이어(캐릭터 아래) depth. 앞 레이어는 frontDepth. */
  backDepth?: number;
  frontDepth?: number;
  /** true면 카메라를 따라 움직이지 않는 화면 고정 레이어 (날씨, 화면 전환) */
  fixed?: boolean;
  /** 레이어 전체 투명도 (예: 약한 눈보라) */
  alpha?: number;
}

/**
 * pixelfx 이펙트를 Phaser 씬에 올리는 계층 (docs/04-기술설계.md §3).
 * 씬마다 하나 만들고, 씬 update에서 `update(delta)`를 부른다. 끝난 이펙트는 자동으로 제거된다.
 */
export class FxLayer {
  private readonly active: Fx[] = [];
  private readonly acts: Act[] = [];
  private readonly back: FxSurface;
  private readonly front: FxSurface;
  private readonly keys: Record<FxLayerName, string>;
  private static nextId = 0;

  private readonly scene: Phaser.Scene;

  constructor(scene: Phaser.Scene, config: FxLayerConfig) {
    this.scene = scene;
    const id = FxLayer.nextId++;
    this.keys = { back: `fx-back-${id}`, front: `fx-front-${id}` };
    const { width, height, backDepth = -10, frontDepth = 1000, fixed = false, alpha = 1 } = config;
    this.back = new FxSurface(scene, this.keys.back, width, height, backDepth);
    this.front = new FxSurface(scene, this.keys.front, width, height, frontDepth);
    for (const surface of [this.back, this.front]) {
      surface.sprite.setAlpha(alpha);
      if (fixed) surface.sprite.setScrollFactor(0);
    }
    scene.events.once(Phaser.Scenes.Events.SHUTDOWN, () => this.destroy());
  }

  /** 이펙트 하나를 (x, y)에 재생한다. 반환값의 stop()으로 루프 이펙트를 끝낼 수 있다. */
  spawn(effect: FxModule, options: FxOptions = {}): Fx {
    const fx = createFx(effect, options);
    this.active.push(fx);
    return fx;
  }

  /**
   * 캐릭터 동작까지 포함한 이펙트(act)를 재생한다. 캐릭터·허수아비는 front 레이어에 그려진다.
   * 타격 정지 중에는 레이어의 다른 이펙트도 함께 멈춘다.
   */
  play(effect: FxModule, options: FxOptions = {}): Act {
    const act = createAct(effect, options);
    this.acts.push(act);
    return act;
  }

  /** 재생 중인 act를 즉시 뺀다 (예: 대기 자세를 시전 동작으로 교체할 때) */
  remove(act: Act): void {
    const i = this.acts.indexOf(act);
    if (i >= 0) this.acts.splice(i, 1);
  }

  get count(): number {
    return this.active.length + this.acts.length;
  }

  /** 재생 중인 act들이 요청한 화면 흔들림 [x, y] (px). 가장 큰 값 */
  get shake(): [number, number] {
    let sx = 0;
    let sy = 0;
    for (const act of this.acts) {
      const [x, y] = act.shake;
      if (Math.abs(x) > Math.abs(sx)) sx = x;
      if (Math.abs(y) > Math.abs(sy)) sy = y;
    }
    return [sx, sy];
  }

  /** act 중 하나라도 타격 정지 중이면 true */
  get frozen(): boolean {
    return this.acts.some((act) => act.frozen);
  }

  /** step + render. 중간에 끼어들 일이 없으면 이것만 부르면 된다. */
  update(deltaMs: number): void {
    this.step(deltaMs);
    this.render();
  }

  /**
   * 시간을 진행하고 끝난 이펙트를 뺀다. 그리기는 render()에서.
   * @param deltaMs Phaser가 넘겨 주는 프레임 간격(ms)
   */
  step(deltaMs: number): void {
    // 탭 전환 등으로 생긴 큰 간격은 잘라서 이펙트가 한 번에 건너뛰지 않게 한다
    const dt = Math.min(deltaMs, 100) / 1000;
    // act가 타격 정지 중이면 독립 이펙트도 같이 멈춰야 "때리는 순간"이 산다
    const frozen = this.frozen;
    for (const act of [...this.acts]) act.update(dt);
    if (!frozen) for (const fx of this.active) fx.update(dt);
    for (let i = this.active.length - 1; i >= 0; i--) {
      if (this.active[i].done()) this.active.splice(i, 1);
    }
    for (let i = this.acts.length - 1; i >= 0; i--) {
      if (this.acts[i].done()) this.acts.splice(i, 1);
    }
  }

  /** 지금 상태를 텍스처로 그린다 */
  render(): void {
    const hasContent = this.count > 0;
    this.back.begin();
    this.front.begin();
    for (const fx of this.active) fx.draw(this.back.frame, 'back');
    for (const act of this.acts) act.draw(this.front.frame);
    for (const fx of this.active) fx.draw(this.front.frame, 'front');
    this.back.flush(hasContent);
    this.front.flush(hasContent);
  }

  destroy(): void {
    this.active.length = 0;
    this.acts.length = 0;
    this.back.destroy(this.keys.back, this.scene);
    this.front.destroy(this.keys.front, this.scene);
  }
}
