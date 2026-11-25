// 전투 화면 이펙트 (docs/06-이펙트매핑.md §1-1). 학생 마법은 연습장 프리셋(presets.ts)을 다시 쓰고,
// 캐릭터를 직접 그리는 act 프리셋(FIRE_2·FROST_3)만 전투용 이펙트로 바꾼다 (전투 화면은 캐릭터를 따로 그리므로).
import * as blinkOut from 'pixelfx/fx/arcane/blink-out';
import * as fireball from 'pixelfx/fx/fire/fireball';
import * as blessing from 'pixelfx/fx/holy/blessing';
import * as heal from 'pixelfx/fx/holy/heal';
import * as blizzardVortex from 'pixelfx/fx/ice/blizzard-vortex';
import * as freeze from 'pixelfx/fx/ice/freeze';
import * as iceShatter from 'pixelfx/fx/ice/ice-shatter';
import * as hitSpark from 'pixelfx/fx/impacts/hit-spark';
import * as dissolveBurn from 'pixelfx/fx/spawn/dissolve-burn';
import * as poof from 'pixelfx/fx/spawn/poof';
import * as confetti from 'pixelfx/fx/ui/confetti';
import type { Element } from '../api';
import type { FxLayer } from './FxLayer';
import { SPELL_FX, type FxPreset, type SpellCode } from './presets';

const at = (id: string, effect: FxPreset['effect'], playSeconds?: number): FxPreset => ({
  id,
  effect,
  anchor: 'target',
  offset: { x: 0, y: 0 },
  act: false,
  ...(playSeconds === undefined ? {} : { playSeconds }),
});

/** 학생이 쓰는 마법 6종의 전투 연출 */
export const BATTLE_SPELL_FX: Readonly<Record<SpellCode, FxPreset>> = {
  FIRE_1: SPELL_FX.FIRE_1,
  // 연습장은 던지는 동작(act). 전투에서는 화염구만 대상까지 날린다
  FIRE_2: {
    id: 'fire/fireball',
    effect: fireball,
    anchor: 'caster',
    offset: { x: 14, y: -16 },
    act: false,
    playSeconds: 0.5,
    travel: true,
  },
  FIRE_3: SPELL_FX.FIRE_3,
  FROST_1: SPELL_FX.FROST_1,
  FROST_2: SPELL_FX.FROST_2,
  // 연습장은 서리 폭발 동작(act). 전투에서는 대상 위치에 눈보라 소용돌이
  FROST_3: at('ice/blizzard-vortex', blizzardVortex, 1.4),
};

/** 마법 외 사건 */
export const EVENT_FX = {
  hit: at('impacts/hit-spark', hitSpark),
  /** 몬스터 마법: 같은 원소 1단계를 대상 위치에 (몬스터는 왼쪽을 보므로 날아가는 이펙트는 쓰지 않는다) */
  monsterFire: SPELL_FX.FIRE_1,
  monsterFrost: at('ice/freeze', freeze),
  defeat: at('spawn/poof', poof),
  defeatFire: at('spawn/dissolve-burn', dissolveBurn),
  defeatFrost: at('ice/ice-shatter', iceShatter),
  levelUp: at('holy/blessing', blessing, 2),
  victory: at('ui/confetti', confetti),
  flee: at('arcane/blink-out', blinkOut),
  /** 물약 (docs/06 §1-1 회복) */
  heal: at('holy/heal', heal),
} as const satisfies Record<string, FxPreset>;

export interface Spot {
  x: number;
  y: number;
}

/** 전투 화면에서 이펙트를 재생한다. 씬 update에서 fx.step()과 render() 사이에 update()를 부른다 */
export class BattleFx {
  private readonly layer: FxLayer;
  private readonly timers: ((dt: number) => boolean)[] = [];

  constructor(layer: FxLayer) {
    this.layer = layer;
  }

  /** 마법 시전. 학생이면 마법별 연출, 몬스터면 원소 1단계를 대상 위치에 */
  spell(code: string, element: Element | null, from: Spot, to: Spot, byMonster: boolean): void {
    if (!byMonster && code in BATTLE_SPELL_FX) {
      this.play(BATTLE_SPELL_FX[code as SpellCode], from, to);
      return;
    }
    this.play(element === 'FROST' ? EVENT_FX.monsterFrost : EVENT_FX.monsterFire, from, to);
  }

  hit(target: Spot): void {
    this.play(EVENT_FX.hit, target, target);
  }

  defeat(target: Spot, element: Element | null): void {
    const preset =
      element === 'FIRE'
        ? EVENT_FX.defeatFire
        : element === 'FROST'
          ? EVENT_FX.defeatFrost
          : EVENT_FX.defeat;
    this.play(preset, target, target);
  }

  levelUp(at: Spot): void {
    this.play(EVENT_FX.levelUp, at, at);
  }

  victory(at: Spot): void {
    this.play(EVENT_FX.victory, at, at);
  }

  heal(at: Spot): void {
    this.play(EVENT_FX.heal, at, at);
  }

  flee(at: Spot): void {
    this.play(EVENT_FX.flee, at, at);
  }

  update(deltaMs: number): void {
    if (this.layer.frozen) return;
    const dt = Math.min(deltaMs, 100) / 1000;
    for (let i = this.timers.length - 1; i >= 0; i--) {
      if (!this.timers[i](dt)) this.timers.splice(i, 1);
    }
  }

  /** 기준점(시전자/대상)에 오프셋을 더해 재생하고, 루프면 시간이 되면 멈춘다. travel이면 대상까지 날린다 */
  private play(preset: FxPreset, from: Spot, to: Spot): void {
    const base = preset.anchor === 'caster' ? from : to;
    const startX = base.x + preset.offset.x;
    const fx = this.layer.spawn(preset.effect, {
      ...preset.options,
      ...(preset.palette ? { palette: [...preset.palette] } : {}),
      x: startX,
      y: base.y + preset.offset.y,
    });
    const seconds = preset.playSeconds;
    if (seconds === undefined) return;
    const endX = to.x - 4;
    let elapsed = 0;
    this.timers.push((dt) => {
      elapsed += dt;
      if (preset.travel) {
        fx.options.x = Math.round(startX + (endX - startX) * Math.min(1, elapsed / seconds));
      }
      if (elapsed < seconds) return true;
      fx.stop();
      return false;
    });
  }
}
