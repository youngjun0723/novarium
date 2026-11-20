// MVP 마법 6종의 이펙트 프리셋 (docs/06-이펙트매핑.md §1).
// id는 pixelfx 카탈로그 경로(src/fx/<category>/<name>)와 같아야 한다 → presets.test.ts가 확인한다.
import type { FxModule, FxOptions } from 'pixelfx';
import * as fireballThrow from 'pixelfx/fx/moves/fireball-throw';
import * as fireTornado from 'pixelfx/fx/fire/fire-tornado';
import * as frostBreath from 'pixelfx/fx/ice/frost-breath';
import * as frostNova from 'pixelfx/fx/ice/frost-nova';
import * as iceLance from 'pixelfx/fx/ice/ice-lance';
import * as hitSpark from 'pixelfx/fx/impacts/hit-spark';

/** 서버 마법 코드 (docs/03-시스템설계.md §2.1) */
export type SpellCode = 'FIRE_1' | 'FIRE_2' | 'FIRE_3' | 'FROST_1' | 'FROST_2' | 'FROST_3';

export interface FxPreset {
  /** pixelfx 카탈로그 id, 예: 'ice/frost-nova' */
  readonly id: string;
  readonly effect: FxModule;
  /** 어두운 색 → 밝은 색 hex 배열. 없으면 이펙트 기본 팔레트 */
  readonly palette?: readonly string[];
  /** 이펙트를 놓는 기준: 시전자 발밑 또는 대상(허수아비) 발밑 */
  readonly anchor: 'caster' | 'target';
  /** 기준점에서의 오프셋(px, 내부 해상도). 이펙트는 오른쪽을 향한다 */
  readonly offset: { readonly x: number; readonly y: number };
  /** true면 createAct로 시전 동작·타격 정지·흔들림까지 재생 (이펙트에 act가 있어야 함) */
  readonly act: boolean;
  /** 루프 이펙트를 몇 초 재생하고 stop()할지. 원샷은 생략 */
  readonly playSeconds?: number;
  /** true면 시전자 쪽에서 대상까지 playSeconds 동안 날아간다 (투사체) */
  readonly travel?: boolean;
  /** 이펙트 고유 옵션 (예: frost-nova의 reach) */
  readonly options?: Readonly<FxOptions>;
}

// 오프셋은 시작값이다. 연습장(M1-3)에서 허수아비와 맞춰 보며 조정한다.
export const SPELL_FX: Readonly<Record<SpellCode, FxPreset>> = {
  FIRE_1: {
    id: 'impacts/hit-spark',
    effect: hitSpark,
    anchor: 'target',
    offset: { x: -6, y: 0 },
    act: false,
  },
  FIRE_2: {
    id: 'moves/fireball-throw',
    effect: fireballThrow,
    anchor: 'caster',
    offset: { x: 0, y: 0 },
    act: true,
  },
  FIRE_3: {
    id: 'fire/fire-tornado',
    effect: fireTornado,
    anchor: 'target',
    offset: { x: 0, y: 0 },
    act: false,
    playSeconds: 2.4,
  },
  FROST_1: {
    id: 'ice/frost-breath',
    effect: frostBreath,
    anchor: 'caster',
    offset: { x: 8, y: -26 },
    act: false,
    playSeconds: 1.2,
  },
  FROST_2: {
    id: 'ice/ice-lance',
    effect: iceLance,
    anchor: 'caster',
    offset: { x: 12, y: -18 },
    act: false,
    playSeconds: 0.4,
    travel: true,
  },
  FROST_3: {
    id: 'ice/frost-nova',
    effect: frostNova,
    anchor: 'caster',
    offset: { x: 0, y: 0 },
    act: true,
    // 연습장 허수아비(190px)까지 얼음이 닿게 넓힌다 (기본 104)
    options: { reach: 200 },
  },
};
