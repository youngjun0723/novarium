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

  /** 이펙트 파일 하나 (`pixelfx/fx/<category>/<name>`). */
  export interface FxModule {
    meta: FxMeta;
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
    readonly t: number;
    update(dt: number): void;
    draw(frame: Frame, layer?: FxLayerName): void;
    stop(): void;
    done(): boolean;
  }

  export function createFrame(w: number, h: number, ox?: number, oy?: number): Frame;
  export function clearFrame(frame: Frame): Frame;
  export function createFx(mod: FxModule, options?: FxOptions): Fx;
  export function composite(
    frame: Frame,
    out: Uint8ClampedArray,
    bg?: number | Uint32Array | null,
    lightK?: number,
  ): Uint8ClampedArray;
}

declare module 'pixelfx/fx/*' {
  import type { FxMeta } from 'pixelfx';
  export const meta: FxMeta;
}
