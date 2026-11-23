import { describe, expect, it } from 'vitest';
import { RUNES } from '../data/runes';
import { pathLength, resample, scoreStroke, type Pt } from './rune';

// 0~1 상자 안의 꺾인 선 (룬과 같은 좌표계)
const ZIG: Pt[] = [
  { x: 0.1, y: 0.9 },
  { x: 0.3, y: 0.1 },
  { x: 0.5, y: 0.9 },
  { x: 0.7, y: 0.1 },
  { x: 0.9, y: 0.9 },
];

const shift = (pts: Pt[], dx: number, dy: number) => pts.map((p) => ({ x: p.x + dx, y: p.y + dy }));

describe('리샘플', () => {
  it('정확히 n개, 양 끝 점을 지킨다', () => {
    const r = resample(ZIG, 32);

    expect(r).toHaveLength(32);
    expect(r[0]).toEqual(ZIG[0]);
    expect(r[31].x).toBeCloseTo(0.9);
    expect(r[31].y).toBeCloseTo(0.9);
  });

  it('경로를 따라 고른 간격 (꺾이지 않는 선에서는 점 사이 거리가 같다)', () => {
    // 한 직선을 길이가 다른 구간으로 나눠 둔 경로
    const line: Pt[] = [
      { x: 0, y: 0 },
      { x: 0.1, y: 0 },
      { x: 0.7, y: 0 },
      { x: 1, y: 0 },
    ];
    const r = resample(line, 11);
    r.forEach((p, i) => expect(p.x).toBeCloseTo(i / 10, 6));
  });

  it('같은 자리에 찍힌 점(길이 0 구간)이 있어도 깨지지 않는다', () => {
    const r = resample([ZIG[0], ZIG[0], ZIG[1], ZIG[1], ZIG[2]], 10);
    expect(r).toHaveLength(10);
    expect(r.every((p) => Number.isFinite(p.x) && Number.isFinite(p.y))).toBe(true);
  });
});

describe('따라 그리기 채점 (0~1)', () => {
  it('똑같이 그리면 1', () => {
    expect(scoreStroke(ZIG, ZIG)).toBeCloseTo(1, 5);
  });

  it('조금 삐뚤면 여전히 높다', () => {
    expect(scoreStroke(shift(ZIG, 0.02, -0.02), ZIG)).toBeGreaterThanOrEqual(0.85);
  });

  it('많이 벗어날수록 낮아진다', () => {
    const near = scoreStroke(shift(ZIG, 0.05, 0), ZIG);
    const far = scoreStroke(shift(ZIG, 0.15, 0), ZIG);
    expect(far).toBeLessThan(near);
    expect(far).toBeLessThan(0.5);
  });

  it('거꾸로 그리면 모양이 같아도 낮다 (획 순서도 룬의 일부)', () => {
    expect(scoreStroke([...ZIG].reverse(), ZIG)).toBeLessThan(0.5);
  });

  it('반만 그리면 낮다', () => {
    expect(scoreStroke(ZIG.slice(0, 3), ZIG)).toBeLessThan(0.5);
  });

  it('점이 2개 미만이면 0', () => {
    expect(scoreStroke([], ZIG)).toBe(0);
    expect(scoreStroke([ZIG[0]], ZIG)).toBe(0);
  });
});

describe('룬 데이터', () => {
  it('MVP 마법 6종 모두 룬이 있고, 점 3개 이상이 0~1 상자 안에 있다', () => {
    expect(Object.keys(RUNES).sort()).toEqual([
      'FIRE_1',
      'FIRE_2',
      'FIRE_3',
      'FROST_1',
      'FROST_2',
      'FROST_3',
    ]);
    for (const rune of Object.values(RUNES)) {
      expect(rune.length).toBeGreaterThanOrEqual(3);
      for (const p of rune) {
        expect(p.x).toBeGreaterThanOrEqual(0);
        expect(p.x).toBeLessThanOrEqual(1);
        expect(p.y).toBeGreaterThanOrEqual(0);
        expect(p.y).toBeLessThanOrEqual(1);
      }
    }
  });

  it('단계가 높을수록 그릴 길이가 길다 (어려워진다)', () => {
    for (const el of ['FIRE', 'FROST']) {
      const len = [1, 2, 3].map((t) => pathLength(RUNES[`${el}_${t}`]));
      expect(len[0]).toBeLessThan(len[1]);
      expect(len[1]).toBeLessThan(len[2]);
    }
  });
});
