// 온실 쉼터 이펙트 (docs/06-이펙트매핑.md §2 온실 쉼터): 분수(늘) · 졸음(쉬는 동안) · 회복 고리(다 쉬었을 때).
// 문서의 water/bubbles는 물속 수면선을 함께 그려 공중에서 어색해 status/sleep으로 바꿨다 (2026-11-25).
import * as healAoe from 'pixelfx/fx/holy/heal-aoe';
import * as sleep from 'pixelfx/fx/status/sleep';
import * as fountain from 'pixelfx/fx/water/fountain';
import type { Fx } from 'pixelfx';
import type { FxLayer } from './FxLayer';
import type { FxPreset } from './presets';

const at = (id: string, effect: FxPreset['effect']): FxPreset => ({
  id,
  effect,
  anchor: 'target',
  offset: { x: 0, y: 0 },
  act: false,
});

export const GREENHOUSE_FX = {
  /** 루프: 화면에 있는 동안 계속 */
  fountain: at('water/fountain', fountain),
  /** 루프: 쉬는 동안만 머리 위로 Z가 오른다 (일어나면 멈춘다) */
  doze: at('status/sleep', sleep),
  healRing: at('holy/heal-aoe', healAoe),
} as const satisfies Record<string, FxPreset>;

export interface Spot {
  x: number;
  y: number;
}

export class GreenhouseFx {
  private readonly layer: FxLayer;
  private resting: Fx | null = null;

  constructor(layer: FxLayer) {
    this.layer = layer;
  }

  fountain(spot: Spot): void {
    this.spawn(GREENHOUSE_FX.fountain, spot);
  }

  /** 쉬기 시작: 졸음 (이미 쉬는 중이면 그대로) */
  startRest(spot: Spot): void {
    if (this.resting) return;
    this.resting = this.spawn(GREENHOUSE_FX.doze, spot);
  }

  stopRest(): void {
    this.resting?.stop();
    this.resting = null;
  }

  healed(spot: Spot): void {
    this.stopRest();
    this.spawn(GREENHOUSE_FX.healRing, spot);
  }

  private spawn(preset: FxPreset, spot: Spot): Fx {
    return this.layer.spawn(preset.effect, {
      ...preset.options,
      x: spot.x + preset.offset.x,
      y: spot.y + preset.offset.y,
    });
  }
}
