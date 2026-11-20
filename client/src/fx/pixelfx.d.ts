// pixelfx는 타입 선언이 없는 JS 라이브러리라서, 이 프로젝트에서 쓰는 부분만 직접 선언한다.

declare module 'pixelfx' {
  /** pixelfx 프레임 버퍼. color/light는 픽셀당 0xAABBGGRR. */
  export interface Frame {
    w: number;
    h: number;
    ox: number;
    oy: number;
    color: Uint32Array;
    light: Uint32Array;
  }

  export interface FxMeta {
    name?: string;
    duration?: number;
    loop?: boolean;
    fps?: number;
    size?: [number, number];
    origin?: [number, number];
    options?: Record<string, unknown>;
  }

  /** 이펙트 파일 하나 (`pixelfx/fx/<category>/<name>`). act가 있으면 createAct로 캐릭터 동작까지 재생한다. */
  export interface FxModule {
    meta: FxMeta;
    act?: ActSpec;
  }

  /** 캐릭터 자세. 손(fx,fy / bx,by)·발(ffx,fbx) 위치와 웅크림·기울기 등. */
  export type Pose = Record<string, number | boolean>;

  /** act의 타격 순간: 정지(stop)·흔들림(shake, amp)·허수아비 반응(push, straw, skin, shiver). */
  export interface ActHit {
    t: number;
    stop?: number;
    shake?: number;
    amp?: number;
    push?: number;
    straw?: number;
    flash?: number;
    skin?: string | null;
    shiver?: number;
    y?: number;
    /** false면 허수아비 반응 없이 정지·흔들림만 */
    target?: boolean;
    [key: string]: unknown;
  }

  export interface ActSpec {
    target?: { x: number };
    poses?: [number, Pose, string?][];
    hits?: ActHit[];
    [key: string]: unknown;
  }

  export interface Act {
    readonly t: number;
    /** 지금 화면을 흔들 양 [x, y] (px) */
    readonly shake: [number, number];
    /** 타격 정지 중인지 */
    readonly frozen: boolean;
    onHit?: (hit: ActHit) => void;
    update(dt: number): void;
    draw(frame: Frame, options?: { body?: boolean; target?: boolean }): void;
    stop(): void;
    done(): boolean;
  }

  export interface FxOptions {
    x?: number;
    y?: number;
    flip?: boolean;
    angle?: number;
    light?: number;
    seed?: number;
    palette?: string[];
    [key: string]: unknown;
  }

  export type FxLayerName = 'back' | 'front';

  export interface Fx {
    readonly meta: FxMeta;
    /** 생성 때 넘긴 옵션. x, y를 바꾸면 다음 draw부터 그 위치에 그린다 */
    readonly options: FxOptions;
    readonly t: number;
    update(dt: number): void;
    draw(frame: Frame, layer?: FxLayerName): void;
    stop(): void;
    done(): boolean;
  }

  export function createFrame(w: number, h: number, ox?: number, oy?: number): Frame;
  export function clearFrame(frame: Frame): Frame;
  export function createFx(mod: FxModule, options?: FxOptions): Fx;
  export function createAct(mod: FxModule, options?: FxOptions): Act;
  export const READY: Pose;
  export function composite(
    frame: Frame,
    out: Uint8ClampedArray,
    bg?: number | Uint32Array | null,
    lightK?: number,
  ): Uint8ClampedArray;
}

declare module 'pixelfx/fx/*' {
  import type { ActSpec, FxMeta } from 'pixelfx';
  export const meta: FxMeta;
  export const act: ActSpec | undefined;
}
