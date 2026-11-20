// 말 걸기 대상 찾기. Phaser에 의존하지 않는다.

export interface Talkable {
  code: string;
  /** 발밑 위치(px) */
  x: number;
  y: number;
}

/** range(px) 안에서 가장 가까운 대상. 없으면 undefined */
export function findTalkTarget<T extends Talkable>(
  player: { x: number; y: number },
  targets: readonly T[],
  range: number,
): T | undefined {
  let best: T | undefined;
  let bestDistance = range;
  for (const target of targets) {
    const d = Math.hypot(target.x - player.x, target.y - player.y);
    if (d <= bestDistance) {
      best = target;
      bestDistance = d;
    }
  }
  return best;
}
