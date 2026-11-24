// 돌봄소 이펙트 (docs/06-이펙트매핑.md §3): 부화 · 성장 · 훈련 실패 · 먹이(HP 회복).
import * as halo from 'pixelfx/fx/holy/halo';
import * as heal from 'pixelfx/fx/holy/heal';
import * as eggHatch from 'pixelfx/fx/spawn/egg-hatch';
import * as respawnBeam from 'pixelfx/fx/spawn/respawn-beam';
import * as confused from 'pixelfx/fx/status/confused';
import type { FxLayer } from './FxLayer';
import type { FxPreset } from './presets';

const at = (id: string, effect: FxPreset['effect'], playSeconds?: number): FxPreset => ({
  id,
  effect,
  anchor: 'target',
  offset: { x: 0, y: 0 },
  act: false,
  ...(playSeconds === undefined ? {} : { playSeconds }),
});

export const NURSERY_FX = {
  hatch: at('spawn/egg-hatch', eggHatch),
  /** 성장은 두 이펙트를 겹친다 (빛기둥 + 머리 위 고리) */
  growBeam: at('spawn/respawn-beam', respawnBeam),
  growHalo: at('holy/halo', halo, 2),
  trainFail: at('status/confused', confused, 1.6),
  heal: at('holy/heal', heal),
} as const satisfies Record<string, FxPreset>;

export interface Spot {
  x: number;
  y: number;
}

/** 돌봄소 화면 이펙트. 씬 update에서 layer.update(delta) 뒤에 update(delta)를 부른다 */
export class NurseryFx {
  private readonly layer: FxLayer;
  private readonly timers: ((dt: number) => boolean)[] = [];

  constructor(layer: FxLayer) {
    this.layer = layer;
  }

  hatch(spot: Spot): void {
    this.play(NURSERY_FX.hatch, spot);
  }

  grow(spot: Spot): void {
    this.play(NURSERY_FX.growBeam, spot);
    this.play(NURSERY_FX.growHalo, { x: spot.x, y: spot.y - 14 });
  }

  trainFail(spot: Spot): void {
    this.play(NURSERY_FX.trainFail, { x: spot.x, y: spot.y - 14 });
  }

  heal(spot: Spot): void {
    this.play(NURSERY_FX.heal, spot);
  }

  update(deltaMs: number): void {
    const dt = Math.min(deltaMs, 100) / 1000;
    for (let i = this.timers.length - 1; i >= 0; i--) {
      if (!this.timers[i](dt)) this.timers.splice(i, 1);
    }
  }

  /** 루프 이펙트는 playSeconds 뒤에 멈춘다 */
  private play(preset: FxPreset, spot: Spot): void {
    const fx = this.layer.spawn(preset.effect, {
      ...preset.options,
      x: spot.x + preset.offset.x,
      y: spot.y + preset.offset.y,
    });
    const seconds = preset.playSeconds;
    if (seconds === undefined) return;
    let elapsed = 0;
    this.timers.push((dt) => {
      elapsed += dt;
      if (elapsed < seconds) return true;
      fx.stop();
      return false;
    });
  }
}
