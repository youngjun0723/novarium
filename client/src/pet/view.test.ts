import { describe, expect, it } from 'vitest';
import type { PetInfo } from '../api';
import { actionsFor, adoptable, PET_NAMES, remainingText, toggleParty } from './view';

/** 응답을 받은 순간 (performance.now 기준 ms) */
const RECEIVED = 1_000;

function pet(overrides: Partial<PetInfo> = {}): PetInfo {
  return {
    id: 1,
    species: 'PIKO',
    element: 'FIRE',
    stage: 'BABY',
    hunger: 80,
    affection: 0,
    str: 0,
    agi: 0,
    mag: 0,
    level: 1,
    exp: 0,
    hp: 46,
    stats: { maxHp: 46, maxMp: 0, atk: 6, mag: 6, def: 5, spd: 8 },
    inParty: false,
    obtainedAt: '2026-11-24T02:00:00Z',
    hatchAt: null,
    patsLeft: 10,
    ...overrides,
  };
}

describe('actionsFor', () => {
  it('알은 부화만, 서버가 준 남은 초를 받은 순간부터 센다 (기기 시계와 무관)', () => {
    const egg = pet({ stage: 'EGG', secondsToHatch: 300 });
    const a = actionsFor(egg, RECEIVED, RECEIVED);
    expect(a.hatch).toBe('wait');
    expect(a.hatchInMs).toBe(300_000);
    expect(a.feed || a.pat || a.train || a.party).toBe(false);

    expect(actionsFor(egg, RECEIVED + 299_000, RECEIVED).hatch).toBe('wait');
    expect(actionsFor(egg, RECEIVED + 300_000, RECEIVED).hatch).toBe('ready');
    expect(actionsFor(pet({ stage: 'EGG', secondsToHatch: 0 }), RECEIVED, RECEIVED).hatch).toBe(
      'ready',
    );
  });

  it('부화한 펫은 부화 버튼이 없고 돌봄·파티를 할 수 있다', () => {
    const a = actionsFor(pet(), RECEIVED, RECEIVED);
    expect(a.hatch).toBe('none');
    expect(a).toMatchObject({ feed: true, pat: true, train: true, party: true });
  });

  it('배도 HP도 가득이면 먹이를 줄 수 없고, HP가 줄었으면 배가 불러도 줄 수 있다', () => {
    expect(actionsFor(pet({ hunger: 100 }), RECEIVED, RECEIVED).feed).toBe(false);
    expect(actionsFor(pet({ hunger: 100, hp: 1 }), RECEIVED, RECEIVED).feed).toBe(true);
  });

  it('배고픔 20 미만이면 훈련 불가, 오늘 쓰다듬기를 다 썼으면 쓰다듬기 불가', () => {
    expect(actionsFor(pet({ hunger: 19 }), RECEIVED, RECEIVED).train).toBe(false);
    expect(actionsFor(pet({ hunger: 20 }), RECEIVED, RECEIVED).train).toBe(true);
    expect(actionsFor(pet({ patsLeft: 0 }), RECEIVED, RECEIVED).pat).toBe(false);
  });
});

describe('toggleParty', () => {
  it('넣고 빼고, 최대 2마리를 넘으면 null', () => {
    expect(toggleParty([], 3)).toEqual([3]);
    expect(toggleParty([3], 3)).toEqual([]);
    expect(toggleParty([1, 2], 3)).toBeNull();
    expect(toggleParty([1, 2], 2)).toEqual([1]);
  });
});

describe('adoptable', () => {
  it('아직 없는 종만 받을 수 있다', () => {
    expect(adoptable([])).toEqual(['PIKO', 'MOCHI']);
    expect(adoptable([pet({ species: 'PIKO' })])).toEqual(['MOCHI']);
    expect(adoptable([pet({ species: 'PIKO' }), pet({ species: 'MOCHI' })])).toEqual([]);
  });
});

describe('표시', () => {
  it('남은 시간은 분:초, 지났으면 0:00', () => {
    expect(remainingText(5 * 60_000 + 7_000)).toBe('5:07');
    expect(remainingText(-1)).toBe('0:00');
  });

  it('종 이름이 있다', () => {
    expect(PET_NAMES.PIKO).toContain('피코');
    expect(PET_NAMES.MOCHI).toContain('모찌');
  });
});
