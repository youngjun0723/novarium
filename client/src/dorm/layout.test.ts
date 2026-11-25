import { describe, expect, it } from 'vitest';
import type { DormFurniture } from '../api';
import {
  checkPlace,
  footprint,
  layoutChanged,
  nextRotation,
  placedAt,
  remaining,
  type Spot,
} from './layout';

const ROOM = { width: 10, height: 6 };
const SIZES = {
  CHAIR: { width: 1, height: 1 },
  SOFA: { width: 2, height: 1 },
  RUG: { width: 2, height: 2 },
};
const at = (itemCode: string, x: number, y: number, rotation: Spot['rotation'] = 0): Spot => ({
  itemCode,
  x,
  y,
  rotation,
});
const owned = (itemCode: string, n: number): DormFurniture => ({
  itemCode,
  name: itemCode,
  width: 1,
  height: 1,
  theme: 'COMMON',
  owned: n,
  placed: 0,
});

describe('기숙사 배치 (서버 DormLayout과 같은 규칙, 판정은 서버)', () => {
  it('90·270도면 가로·세로가 바뀐다', () => {
    expect(footprint(SIZES.SOFA, 0)).toEqual({ width: 2, height: 1 });
    expect(footprint(SIZES.SOFA, 90)).toEqual({ width: 1, height: 2 });
    expect(footprint(SIZES.SOFA, 180)).toEqual({ width: 2, height: 1 });
    expect(footprint(SIZES.SOFA, 270)).toEqual({ width: 1, height: 2 });
  });

  it('회전은 0 → 90 → 180 → 270 → 0', () => {
    expect([0, 90, 180, 270].map((r) => nextRotation(r as Spot['rotation']))).toEqual([
      90, 180, 270, 0,
    ]);
  });

  it('놓을 수 있는지: 범위 → 겹침 → 남은 개수 순', () => {
    expect(checkPlace(ROOM, [], at('SOFA', 8, 5), SIZES, 1)).toBe('OK');
    expect(checkPlace(ROOM, [], at('SOFA', 9, 5), SIZES, 1)).toBe('OUT');
    expect(checkPlace(ROOM, [], at('SOFA', 9, 4, 90), SIZES, 1)).toBe('OK');
    expect(checkPlace(ROOM, [], at('CHAIR', -1, 0), SIZES, 1)).toBe('OUT');
    expect(checkPlace(ROOM, [at('RUG', 0, 0)], at('CHAIR', 1, 1), SIZES, 1)).toBe('OVERLAP');
    expect(checkPlace(ROOM, [at('RUG', 0, 0)], at('CHAIR', 2, 1), SIZES, 1)).toBe('OK');
    expect(checkPlace(ROOM, [], at('CHAIR', 0, 0), SIZES, 0)).toBe('NONE_LEFT');
    expect(checkPlace(ROOM, [at('RUG', 0, 0)], at('CHAIR', 9, 9), SIZES, 0)).toBe('OUT');
  });

  it('칸을 누르면 그 칸을 차지한 가구를 찾는다', () => {
    const layout = [at('RUG', 0, 0), at('SOFA', 5, 2, 90)];
    expect(placedAt(layout, SIZES, 1, 1)).toBe(0);
    expect(placedAt(layout, SIZES, 5, 3)).toBe(1);
    expect(placedAt(layout, SIZES, 6, 2)).toBe(-1);
  });

  it('남은 개수 = 가진 수 - 지금 배치에 놓은 수', () => {
    const left = remaining(
      [owned('CHAIR', 3), owned('RUG', 1)],
      [at('CHAIR', 0, 0), at('RUG', 2, 2)],
    );
    expect(left.get('CHAIR')).toBe(2);
    expect(left.get('RUG')).toBe(0);
  });

  it('바뀌었는지는 놓인 자리로 본다 (들었다 같은 자리에 다시 놓아 순서만 바뀌면 그대로)', () => {
    const a = [at('CHAIR', 0, 0), at('RUG', 2, 2)];
    expect(layoutChanged(a, [...a])).toBe(false);
    expect(layoutChanged(a, [at('RUG', 2, 2), at('CHAIR', 0, 0)])).toBe(false);
    expect(layoutChanged(a, [at('CHAIR', 0, 0)])).toBe(true);
    expect(layoutChanged(a, [at('CHAIR', 0, 0), at('RUG', 2, 2, 90)])).toBe(true);
  });
});
