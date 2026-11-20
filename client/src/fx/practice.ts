// 연습장(PracticeScene)용 시전 연출. pixelfx act 형식으로 시전자 자세·타격·정지·흔들림을 만든다.
import { READY } from 'pixelfx';
import type { Act, ActHit, ActSpec, FxModule, Pose } from 'pixelfx';
import type { FxLayer } from './FxLayer';
import { SPELL_FX, type SpellCode } from './presets';

/** 시전자 발밑에서 허수아비까지 거리(px). moves/fireball-throw가 190 고정이라 여기에 맞춘다. */
export const TARGET_DISTANCE = 190;

// 자세 (pixelfx moves/ice-lance-throw, ice/frost-nova의 자세를 참고)
const HOLD: Pose = { ...READY, crouch: 4, fx: 18, fy: -22, bx: 11, by: -17, ffx: 10, fbx: -8 };
const THRUST: Pose = {
  ...READY,
  x: 4,
  crouch: 4,
  lean: 5,
  fx: 19,
  fy: -24,
  bx: -6,
  by: -24,
  ffx: 13,
  fbx: -10,
};
const RAISE: Pose = { turn: 1.15, crouch: 0, fx: -7, fy: -44, bx: 8, by: -44, ffx: -5, fbx: 6 };

interface CastScript {
  pose: Pose;
  /** 이 시간(초)까지 시전 자세를 유지하고 대기 자세로 돌아간다 */
  hold: number;
  hits: ActHit[];
}

/** act가 없는 마법의 시전 연출. 이펙트 자체는 t=0에 따로 재생한다. */
const SCRIPTS: Partial<Record<SpellCode, CastScript>> = {
  FIRE_1: {
    pose: THRUST,
    hold: 0.4,
    hits: [{ t: 0.02, stop: 0.06, shake: 0.12, amp: 1, push: 0.8, straw: 4, flash: 0.05 }],
  },
  FIRE_3: {
    pose: RAISE,
    hold: 2.4,
    hits: [
      { t: 0.25, stop: 0.08, shake: 0.3, amp: 2, push: 1.2, straw: 8 },
      { t: 1.0, shake: 0.3, amp: 2, push: 1.2, straw: 8 },
      { t: 1.8, stop: 0.12, shake: 0.45, amp: 3, push: 2.4, straw: 16, skin: 'char' },
      { t: 3.4, push: 0, straw: 0, flash: 0, skin: null },
    ],
  },
  FROST_1: {
    pose: HOLD,
    hold: 1.2,
    hits: [
      { t: 0.3, push: 0.6, straw: 4, skin: 'ice', shiver: 1.2 },
      { t: 2.4, push: 0, straw: 0, flash: 0, skin: null },
    ],
  },
  FROST_2: {
    pose: THRUST,
    hold: 0.6,
    hits: [
      { t: 0.4, stop: 0.12, shake: 0.2, amp: 2, push: 2.2, straw: 12, skin: 'ice', shiver: 1.4 },
      { t: 2.4, push: 0, straw: 0, flash: 0, skin: null },
    ],
  },
};

function scriptedModule(script: CastScript): FxModule {
  const end = Math.max(script.hold + 0.5, ...script.hits.map((h) => h.t + 0.2));
  const act: ActSpec = {
    target: { x: TARGET_DISTANCE },
    poses: [
      [-0.3, READY],
      [-0.02, script.pose],
      [0, script.pose, 'snap'],
      [script.hold, script.pose],
      [script.hold + 0.4, READY],
      [end, READY],
    ],
    hits: script.hits,
  };
  // 이펙트를 그리지 않는 빈 모듈: 캐릭터·허수아비·정지·흔들림만 담당한다
  return Object.assign({ meta: { duration: end, loop: false }, act }, { draw() {} });
}

/** 마법을 시전하지 않을 때 서 있는 시전자와 허수아비 */
const IDLE_ACT: ActSpec = { target: { x: TARGET_DISTANCE }, poses: [[0, READY]] };
const IDLE: FxModule = Object.assign(
  { meta: { duration: 1, loop: true }, act: IDLE_ACT },
  { draw() {} },
);

export interface Stage {
  /** 시전자 발밑 위치 */
  casterX: number;
  floorY: number;
}

/** 연습장 무대: 대기 상태를 유지하고, 마법을 시전하면 끝날 때까지 연출한 뒤 대기로 돌아간다. */
export class PracticeStage {
  private current: Act;
  private casting = false;
  private readonly layer: FxLayer;
  private readonly stage: Stage;

  constructor(layer: FxLayer, stage: Stage) {
    this.layer = layer;
    this.stage = stage;
    this.current = this.idle();
  }

  get busy(): boolean {
    return this.casting;
  }

  cast(code: SpellCode): void {
    if (this.casting) return;
    const preset = SPELL_FX[code];
    const { casterX, floorY } = this.stage;
    this.layer.remove(this.current);
    this.casting = true;

    if (preset.act) {
      const effect: FxModule = {
        ...preset.effect,
        act: { ...preset.effect.act, target: { x: TARGET_DISTANCE } },
      };
      this.current = this.layer.play(effect, { ...preset.options, x: casterX, y: floorY });
      return;
    }

    const script = SCRIPTS[code];
    if (!script) throw new Error(`연습장 시전 연출 없음: ${code}`);
    this.current = this.layer.play(scriptedModule(script), { x: casterX, y: floorY });
    this.spawnEffect(code);
  }

  /** act 없는 마법의 이펙트를 기준점·오프셋에 재생하고, 투사체면 대상까지 날린다 */
  private spawnEffect(code: SpellCode): void {
    const preset = SPELL_FX[code];
    const { casterX, floorY } = this.stage;
    const targetX = casterX + TARGET_DISTANCE;
    const baseX = preset.anchor === 'caster' ? casterX : targetX;
    const fx = this.layer.spawn(preset.effect, {
      ...preset.options,
      // palette: undefined를 넘기면 이펙트 기본 팔레트를 덮어쓰므로 있을 때만 넣는다
      ...(preset.palette ? { palette: [...preset.palette] } : {}),
      x: baseX + preset.offset.x,
      y: floorY + preset.offset.y,
    });
    if (preset.playSeconds === undefined) return;

    const startX = baseX + preset.offset.x;
    const endX = targetX - 4;
    const seconds = preset.playSeconds;
    let elapsed = 0;
    const tick = (dt: number): boolean => {
      elapsed += dt;
      if (preset.travel) {
        const k = Math.min(1, elapsed / seconds);
        fx.options.x = Math.round(startX + (endX - startX) * k);
      }
      if (elapsed >= seconds) {
        fx.stop();
        return false;
      }
      return true;
    };
    this.timers.push(tick);
  }

  private readonly timers: ((dt: number) => boolean)[] = [];

  /**
   * 씬 update에서 FxLayer.step()과 render() 사이에 부른다.
   * 시전이 끝난 프레임에 바로 대기 자세로 바꿔서 캐릭터가 한 프레임도 사라지지 않게 한다.
   */
  update(deltaMs: number): void {
    const dt = Math.min(deltaMs, 100) / 1000;
    if (!this.layer.frozen) {
      for (let i = this.timers.length - 1; i >= 0; i--) {
        if (!this.timers[i](dt)) this.timers.splice(i, 1);
      }
    }
    if (this.casting && this.current.done()) {
      this.layer.remove(this.current);
      this.casting = false;
      this.current = this.idle();
    }
  }

  private idle(): Act {
    const { casterX, floorY } = this.stage;
    return this.layer.play(IDLE, { x: casterX, y: floorY });
  }
}
