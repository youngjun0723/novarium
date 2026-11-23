// 들판의 몬스터 심볼: 집 근처를 배회하다 플레이어와 닿으면 전투 (docs/03-시스템설계.md §3.1).
// 심볼은 연출일 뿐이고, 실제 몬스터 구성은 서버가 조우표로 정한다. Phaser에 의존하지 않는다.
import type { Point } from './tilemap';

export interface WanderConfig {
  tileSize: number;
  /** 집에서 이 칸 수 안에서만 돌아다닌다 */
  radiusTiles: number;
  /** px/s */
  speed: number;
  /** 멈춰 쉬는 시간 범위 [최소, 최대] ms */
  pauseMs: readonly [number, number];
}

export interface SymbolState {
  /** 집 칸 */
  home: Point;
  /** 발밑 좌표 (px) */
  x: number;
  y: number;
  /** 걸어가는 목표 (px). 쉬는 중이면 null */
  target: Point | null;
  pauseMs: number;
}

/** 0 이상 1 미만 (Math.random과 같은 모양, 테스트에서 고정) */
export type Rng = () => number;

/** 칸 (tx, ty)가 막혔는지 */
export type Blocked = (tx: number, ty: number) => boolean;

const PICK_ATTEMPTS = 6;

const footOf = (tile: Point, size: number): Point => ({
  x: tile.x * size + size / 2,
  y: tile.y * size + size - 2,
});

const pause = (config: WanderConfig, rng: Rng) =>
  config.pauseMs[0] + rng() * (config.pauseMs[1] - config.pauseMs[0]);

export function createSymbol(home: Point, config: WanderConfig, rng: Rng): SymbolState {
  const foot = footOf(home, config.tileSize);
  return { home, x: foot.x, y: foot.y, target: null, pauseMs: pause(config, rng) };
}

/** 쉬는 시간이 끝나면 집 반경 안에서 막히지 않은 칸을 골라 걸어가고, 도착하면 다시 쉰다 */
export function stepSymbol(
  s: SymbolState,
  deltaMs: number,
  config: WanderConfig,
  blocked: Blocked,
  rng: Rng,
): void {
  if (!s.target) {
    s.pauseMs -= deltaMs;
    if (s.pauseMs > 0) return;
    s.target = pickTarget(s, config, blocked, rng);
    if (!s.target) s.pauseMs = pause(config, rng);
    return;
  }
  const dx = s.target.x - s.x;
  const dy = s.target.y - s.y;
  const dist = Math.hypot(dx, dy);
  const step = (config.speed * deltaMs) / 1000;
  if (dist <= step) {
    s.x = s.target.x;
    s.y = s.target.y;
    s.target = null;
    s.pauseMs = pause(config, rng);
    return;
  }
  s.x += (dx / dist) * step;
  s.y += (dy / dist) * step;
}

function pickTarget(
  s: SymbolState,
  config: WanderConfig,
  blocked: Blocked,
  rng: Rng,
): Point | null {
  const r = config.radiusTiles;
  for (let i = 0; i < PICK_ATTEMPTS; i++) {
    const tile = {
      x: s.home.x - r + Math.floor(rng() * (2 * r + 1)),
      y: s.home.y - r + Math.floor(rng() * (2 * r + 1)),
    };
    const foot = footOf(tile, config.tileSize);
    if (pathClear(s, foot, config.tileSize, blocked)) return foot;
  }
  return null;
}

/** 지금 자리에서 목표까지 곧게 갈 때 지나는 칸이 모두 열려 있는지 (반 칸 간격으로 확인) */
function pathClear(from: Point, to: Point, size: number, blocked: Blocked): boolean {
  const dist = Math.hypot(to.x - from.x, to.y - from.y);
  const samples = Math.max(1, Math.ceil(dist / (size / 2)));
  for (let i = 0; i <= samples; i++) {
    const x = from.x + ((to.x - from.x) * i) / samples;
    const y = from.y + ((to.y - from.y) * i) / samples;
    // 발밑 1px 위의 칸 (플레이어 문 판정과 같은 기준)
    if (blocked(Math.floor(x / size), Math.floor((y - 1) / size))) return false;
  }
  return true;
}

/** 발밑 사이 거리가 radius 이하 */
export function touches(a: Point, b: Point, radius: number): boolean {
  const dx = a.x - b.x;
  const dy = a.y - b.y;
  return dx * dx + dy * dy <= radius * radius;
}

/**
 * 닿은 심볼을 잠시 숨긴다. 장소를 오가면 씬이 다시 만들어지므로 씬 밖(모듈)에 하나 두고 쓴다.
 * 키는 "맵 id:심볼 번호".
 */
export class RespawnTimers {
  private readonly hiddenUntil = new Map<string, number>();
  private readonly durationMs: number;

  constructor(durationMs: number) {
    this.durationMs = durationMs;
  }

  hide(key: string, now: number): void {
    this.hiddenUntil.set(key, now + this.durationMs);
  }

  isHidden(key: string, now: number): boolean {
    const until = this.hiddenUntil.get(key);
    return until !== undefined && now < until;
  }
}
