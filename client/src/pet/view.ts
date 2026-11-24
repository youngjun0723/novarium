// 돌봄소 화면의 순수 로직 (Phaser 없이 Vitest). 버튼을 켜고 끄는 것은 안내일 뿐, 규칙은 서버가 다시 검사한다.
import type { PetInfo, PetStage, PetStat, Species } from '../api';

/** docs/03 §6 (서버 balance.pet과 같은 값 — 화면 안내용) */
const MAX_HUNGER = 100;
const MIN_HUNGER_TO_TRAIN = 20;
export const MAX_PARTY = 2;
export const TRAIN_ENERGY = 10;

export const PET_NAMES: Readonly<Record<Species, string>> = {
  PIKO: '불씨여우 피코',
  MOCHI: '서리날개 모찌',
};

export const STAGE_LABEL: Readonly<Record<PetStage, string>> = {
  EGG: '알',
  BABY: '아기',
  ADULT: '성체',
};

export const STAT_LABEL: Readonly<Record<PetStat, string>> = {
  STR: '힘',
  AGI: '민첩',
  MAG: '마력',
};

export interface PetActions {
  /** 알: 부화 가능(ready)·기다림(wait), 부화했으면 none */
  hatch: 'ready' | 'wait' | 'none';
  /** wait일 때 남은 시간 (ms) */
  hatchInMs: number;
  feed: boolean;
  pat: boolean;
  train: boolean;
  party: boolean;
}

/**
 * @param now 지금 (performance.now() 같은 단조 시계, ms)
 * @param receivedAt 이 펫 정보를 받은 순간 (같은 시계). 부화 남은 시간은 서버가 준 secondsToHatch를 여기서부터 센다
 */
export function actionsFor(pet: PetInfo, now: number, receivedAt: number): PetActions {
  if (pet.stage === 'EGG') {
    const left = (pet.secondsToHatch ?? 0) * 1000 - (now - receivedAt);
    return {
      hatch: left > 0 ? 'wait' : 'ready',
      hatchInMs: Math.max(0, left),
      feed: false,
      pat: false,
      train: false,
      party: false,
    };
  }
  return {
    hatch: 'none',
    hatchInMs: 0,
    // 배도 HP도 가득이면 서버가 거절한다 (PET_FULL)
    feed: pet.hunger < MAX_HUNGER || pet.hp < pet.stats.maxHp,
    pat: pet.patsLeft > 0,
    train: pet.hunger >= MIN_HUNGER_TO_TRAIN,
    party: true,
  };
}

/** 파티에 넣거나 뺀다. 최대치를 넘으면 null */
export function toggleParty(current: readonly number[], id: number): number[] | null {
  if (current.includes(id)) return current.filter((x) => x !== id);
  if (current.length >= MAX_PARTY) return null;
  return [...current, id];
}

/** 아직 없는 종 (종마다 1마리) */
export function adoptable(pets: readonly PetInfo[]): Species[] {
  const owned = new Set(pets.map((p) => p.species));
  return (['PIKO', 'MOCHI'] as const).filter((s) => !owned.has(s));
}

export function remainingText(ms: number): string {
  const total = Math.max(0, Math.ceil(ms / 1000));
  return `${Math.floor(total / 60)}:${String(total % 60).padStart(2, '0')}`;
}
