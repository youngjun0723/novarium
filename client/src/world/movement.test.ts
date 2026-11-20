import { describe, expect, it } from 'vitest';
import { velocityFor } from './movement';

const none = { up: false, down: false, left: false, right: false };

describe('velocityFor', () => {
  it('입력이 없으면 멈춘다', () => {
    expect(velocityFor(none, 80)).toEqual({ x: 0, y: 0 });
  });

  it('한 방향은 그 방향으로 speed만큼', () => {
    expect(velocityFor({ ...none, right: true }, 80)).toEqual({ x: 80, y: 0 });
    expect(velocityFor({ ...none, up: true }, 80)).toEqual({ x: 0, y: -80 });
  });

  it('대각선도 속도가 같다 (√2배 빨라지지 않음)', () => {
    const v = velocityFor({ ...none, down: true, left: true }, 80);
    expect(Math.hypot(v.x, v.y)).toBeCloseTo(80, 5);
    expect(v.x).toBeLessThan(0);
    expect(v.y).toBeGreaterThan(0);
  });

  it('반대 방향을 함께 누르면 그 축은 상쇄된다', () => {
    expect(velocityFor({ ...none, left: true, right: true }, 80)).toEqual({ x: 0, y: 0 });
  });
});
