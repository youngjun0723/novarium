import { describe, expect, it } from 'vitest';
import type { InventoryItem, RestInfo, ShopItem, Student } from '../api';
import {
  bagActions,
  clampQuantity,
  itemEffectText,
  potionChoices,
  restBlocked,
  restProgress,
  REST_MS,
} from './view';

const item = (over: Partial<ShopItem>): ShopItem => ({
  code: 'X',
  name: 'x',
  type: 'CONSUMABLE',
  price: 10,
  healHp: 0,
  healMp: 0,
  magBonus: 0,
  reqLevel: 1,
  reqYear: 1,
  width: 1,
  height: 1,
  theme: 'COMMON',
  ...over,
});

const student = (over: Partial<Student> = {}): Student => ({
  id: 1,
  name: '루미',
  mainElement: 'FIRE',
  appearance: { skin: 0, hair: 0, outfit: 0 },
  stardust: 100,
  energy: 100,
  maxEnergy: 100,
  nextEnergyAt: null,
  level: 1,
  exp: 0,
  expToNext: 10,
  year: 1,
  credits: 3,
  hp: 50,
  mp: 10,
  stats: { maxHp: 100, maxMp: 20, atk: 5, mag: 5, def: 5, spd: 5 },
  ...over,
});

const bag = (itemCode: string, type: InventoryItem['type'], quantity = 1): InventoryItem => ({
  itemCode,
  name: itemCode,
  type,
  quantity,
});

describe('상점 아이템 설명', () => {
  it('물약은 회복량', () => {
    expect(itemEffectText(item({ healHp: 50 }))).toBe('HP +50');
    expect(itemEffectText(item({ healMp: 20 }))).toBe('MP +20');
  });

  it('가구는 기숙사용이라고 크기와 함께 (마을 상점의 깃발도)', () => {
    expect(itemEffectText(item({ type: 'FURNITURE', width: 2, height: 1 }))).toBe(
      '기숙사 가구 · 2×1칸',
    );
  });

  it('지팡이는 마력과 장착 조건 (1학년 조건은 생략)', () => {
    expect(itemEffectText(item({ type: 'STAFF', magBonus: 6, reqLevel: 5 }))).toBe(
      '마력 +6 · Lv5 이상',
    );
    expect(itemEffectText(item({ type: 'STAFF', magBonus: 10, reqLevel: 10, reqYear: 2 }))).toBe(
      '마력 +10 · Lv10 이상 · 2학년',
    );
  });

  it('먹이는 돌봄소에서 쓴다는 안내', () => {
    expect(itemEffectText(item({ type: 'FOOD' }))).toBe('돌봄소에서 펫에게');
  });
});

describe('구매 수량', () => {
  it('1~99 정수로 자른다 (서버도 같은 범위를 검사)', () => {
    expect(clampQuantity(0)).toBe(1);
    expect(clampQuantity(3.7)).toBe(3);
    expect(clampQuantity(150)).toBe(99);
    expect(clampQuantity(Number.NaN)).toBe(1);
  });
});

describe('가방 버튼', () => {
  it('지팡이: 장착한 것은 해제, 나머지는 장착', () => {
    const s = student({ staffItemCode: 'STAFF_OAK' });
    expect(bagActions(bag('STAFF_OAK', 'STAFF'), s)).toEqual({ equip: 'unequip', use: false });
    expect(bagActions(bag('STAFF_APPRENTICE', 'STAFF'), s)).toEqual({
      equip: 'equip',
      use: false,
    });
  });

  it('물약만 쓸 수 있고, 먹이는 버튼이 없다', () => {
    expect(bagActions(bag('HP_POTION', 'CONSUMABLE'), student())).toEqual({ use: true });
    expect(bagActions(bag('PET_FOOD', 'FOOD'), student())).toEqual({ use: false });
  });
});

describe('전투 아이템 메뉴', () => {
  it('가진 소모품만 고를 수 있다', () => {
    const list = [
      bag('HP_POTION', 'CONSUMABLE', 2),
      bag('PET_FOOD', 'FOOD', 3),
      bag('STAFF_OAK', 'STAFF'),
      bag('MP_POTION', 'CONSUMABLE', 0),
    ];
    expect(potionChoices(list).map((i) => i.itemCode)).toEqual(['HP_POTION']);
  });
});

describe('쉼터 휴식', () => {
  const info: RestInfo = { restsLeft: 5, energyCost: 10 };

  it('쉴 수 있으면 null', () => {
    expect(restBlocked(student(), info, false)).toBeNull();
  });

  it('30초를 기다리기 전에 서버가 거절할 이유를 미리 알려 준다 (서버 검사 순서와 같게)', () => {
    expect(restBlocked(student({ energy: 0 }), { restsLeft: 0, energyCost: 10 }, true)).toBe(
      'BATTLE',
    );
    expect(restBlocked(student({ energy: 0 }), { restsLeft: 0, energyCost: 10 }, false)).toBe(
      'LIMIT',
    );
    expect(restBlocked(student({ hp: 100, mp: 20, energy: 0 }), info, false)).toBe('FULL');
    expect(restBlocked(student({ energy: 9 }), info, false)).toBe('ENERGY');
  });

  it('진행률은 0~1, 30초에 가득', () => {
    expect(REST_MS).toBe(30_000);
    expect(restProgress(-5)).toBe(0);
    expect(restProgress(15_000)).toBe(0.5);
    expect(restProgress(40_000)).toBe(1);
  });
});
