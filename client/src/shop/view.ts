// 상점·가방·쉼터 화면의 상태 계산 (Phaser 없음, Vitest). 가격·회복량·조건 판정은 서버가 하고,
// 여기서는 보여 줄 글자와 버튼을 정한다. 서버가 거절할 게 뻔한 요청은 미리 막아 안내만 한다.
import type { InventoryItem, RestInfo, ShopCode, ShopItem, Student } from '../api';

/** 상점 패널 제목 (화면 표시용. 돌봄소는 피핀의 다른 선택지 '돌봄소 가기'와 구분해 '먹이'를 붙인다) */
export const SHOP_NAMES: Readonly<Record<ShopCode, string>> = {
  EMBER_FORGE: '잿불 대장간',
  FROST_WORKSHOP: '서리 공방',
  NURSERY: '돌봄소 먹이',
  ROSALYN_FURNITURE: '로살린 가구점',
};

/** 아이템 한 줄 설명 (수치는 서버 응답 그대로) */
export function itemEffectText(item: ShopItem): string {
  switch (item.type) {
    case 'STAFF': {
      const parts = [`마력 +${item.magBonus}`, `Lv${item.reqLevel} 이상`];
      if (item.reqYear > 1) parts.push(`${item.reqYear}학년`);
      return parts.join(' · ');
    }
    case 'FOOD':
      return '돌봄소에서 펫에게';
    case 'FURNITURE':
      return `기숙사 가구 · ${item.width}×${item.height}칸`;
    default: {
      const parts: string[] = [];
      if (item.healHp > 0) parts.push(`HP +${item.healHp}`);
      if (item.healMp > 0) parts.push(`MP +${item.healMp}`);
      return parts.join(' · ');
    }
  }
}

export const MAX_PURCHASE = 99;

/** 한 번에 1~99개 (서버 PurchaseRequest와 같은 범위) */
export function clampQuantity(n: number): number {
  if (!Number.isFinite(n)) return 1;
  return Math.min(MAX_PURCHASE, Math.max(1, Math.floor(n)));
}

export interface BagActions {
  /** 지팡이면 장착/해제 */
  equip?: 'equip' | 'unequip';
  /** 전투 밖에서 학생에게 쓸 수 있는 소모품 */
  use: boolean;
}

export function bagActions(item: InventoryItem, student: Student): BagActions {
  if (item.type === 'STAFF') {
    return { equip: student.staffItemCode === item.itemCode ? 'unequip' : 'equip', use: false };
  }
  return { use: item.type === 'CONSUMABLE' };
}

/** 전투 아이템 메뉴: 가진 소모품만 */
export function potionChoices(list: readonly InventoryItem[]): InventoryItem[] {
  return list.filter((i) => i.type === 'CONSUMABLE' && i.quantity > 0);
}

// ---- 온실 쉼터 (docs/03 §10) ----

/** 30초 휴식은 화면 연출 (서버는 요청 한 번에 회복 — 2026-11-24 결정) */
export const REST_MS = 30_000;

export type RestBlock = 'BATTLE' | 'LIMIT' | 'FULL' | 'ENERGY';

export const REST_BLOCK_TEXT: Readonly<Record<RestBlock, string>> = {
  BATTLE: '끝나지 않은 전투가 있어요 (전투를 마친 뒤에 쉴 수 있어요)',
  // 횟수·바뀌는 시각은 서버 game-balance.yml 값이라 글에 숫자를 넣지 않는다
  LIMIT: '오늘은 더 쉴 수 없어요 (내일 다시)',
  FULL: '이미 기운이 가득해요',
  ENERGY: '기력이 모자라요',
};

/**
 * 30초를 기다리게 한 뒤에 거절당하지 않게, 서버가 거절할 이유를 미리 찾는다.
 * 서버와 같은 순서 (진행 중 전투 → 오늘 횟수 → 가득 → 기력). 최종 판정은 여전히 서버.
 * 값은 쉬기를 누른 순간 서버에서 다시 읽은 것을 넘긴다 (기력은 시간이 지나면 오르므로).
 */
export function restBlocked(
  student: Student,
  info: RestInfo,
  battleOngoing: boolean,
): RestBlock | null {
  if (battleOngoing) return 'BATTLE';
  if (info.restsLeft <= 0) return 'LIMIT';
  if (student.hp >= student.stats.maxHp && student.mp >= student.stats.maxMp) return 'FULL';
  if (student.energy < info.energyCost) return 'ENERGY';
  return null;
}

export function restProgress(elapsedMs: number): number {
  return Math.min(1, Math.max(0, elapsedMs / REST_MS));
}
