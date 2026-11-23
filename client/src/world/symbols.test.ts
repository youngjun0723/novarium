import { describe, expect, it } from 'vitest';
import { RespawnTimers, createSymbol, stepSymbol, touches, type WanderConfig } from './symbols';

// 5×5 칸 맵, 가운데 (2,2)에서 시작. 오른쪽 열(x=4)은 막혀 있다
const OPEN = [
  [false, false, false, false, true],
  [false, false, false, false, true],
  [false, false, false, false, true],
  [false, false, false, false, true],
  [false, false, false, false, true],
];
const blocked = (tx: number, ty: number) => OPEN[ty]?.[tx] !== false;
const CONFIG: WanderConfig = { tileSize: 16, radiusTiles: 2, speed: 32, pauseMs: [500, 1000] };

/** 0~1 사이 값을 차례로 돌려주는 가짜 난수 */
const seq = (...values: number[]) => {
  let i = 0;
  return () => values[i++ % values.length];
};

describe('심볼 배회', () => {
  it('처음엔 집(칸 가운데 발밑)에 서서 잠깐 쉰다', () => {
    const s = createSymbol({ x: 2, y: 2 }, CONFIG, seq(0));

    expect(s.x).toBe(40);
    expect(s.y).toBe(46);
    expect(s.pauseMs).toBe(500);
  });

  it('쉬는 시간이 끝나면 집 반경 안의 막히지 않은 칸으로 걸어간다', () => {
    const s = createSymbol({ x: 2, y: 2 }, CONFIG, seq(0));
    // 목표 뽑기: dx = -2 + floor(0.99×5) = 2 → x=4는 막힘 → 다시: dx 0 (0.5), dy 1 (0.75)
    stepSymbol(s, 500, CONFIG, blocked, seq(0.99, 0.5, 0.5, 0.75));

    expect(s.target).toEqual({ x: 40, y: 62 });
    stepSymbol(s, 250, CONFIG, blocked, seq(0));
    expect(s.y).toBe(54); // 32px/s × 0.25s
  });

  it('목표에 닿으면 멈추고 다시 쉰다 (넘어가지 않는다)', () => {
    const s = createSymbol({ x: 2, y: 2 }, CONFIG, seq(0));
    stepSymbol(s, 500, CONFIG, blocked, seq(0.5, 0.75));

    stepSymbol(s, 5000, CONFIG, blocked, seq(0.99));

    expect(s.y).toBe(62);
    expect(s.target).toBeNull();
    expect(s.pauseMs).toBeGreaterThanOrEqual(500);
  });

  it('갈 수 있는 칸을 못 찾으면 제자리에서 다시 쉰다', () => {
    const s = createSymbol({ x: 2, y: 2 }, CONFIG, seq(0));
    stepSymbol(s, 500, CONFIG, () => true, seq(0.3));

    expect(s.target).toBeNull();
    expect({ x: s.x, y: s.y }).toEqual({ x: 40, y: 46 });
  });

  it('집 반경 밖으로 나가지 않고 막힌 칸에 서지 않는다', () => {
    const s = createSymbol({ x: 2, y: 2 }, CONFIG, seq(0));
    for (let i = 0; i < 500; i++) {
      stepSymbol(s, 100, CONFIG, blocked, Math.random);
      expect(Math.abs(s.x - 40)).toBeLessThanOrEqual(32);
      expect(Math.abs(s.y - 46)).toBeLessThanOrEqual(32);
      expect(blocked(Math.floor(s.x / 16), Math.floor((s.y - 1) / 16))).toBe(false);
    }
  });
});

describe('닿음 판정', () => {
  it('발밑 사이 거리가 반경 이하면 닿은 것', () => {
    expect(touches({ x: 0, y: 0 }, { x: 6, y: 8 }, 10)).toBe(true);
    expect(touches({ x: 0, y: 0 }, { x: 6, y: 9 }, 10)).toBe(false);
  });
});

describe('재등장 타이머', () => {
  it('닿은 심볼은 정한 시간 동안 숨고 그 뒤 다시 나타난다', () => {
    const timers = new RespawnTimers(30_000);
    timers.hide('ashwind:0', 1000);

    expect(timers.isHidden('ashwind:0', 1000)).toBe(true);
    expect(timers.isHidden('ashwind:0', 30_999)).toBe(true);
    expect(timers.isHidden('ashwind:0', 31_000)).toBe(false);
    expect(timers.isHidden('ashwind:1', 1000)).toBe(false);
  });
});
