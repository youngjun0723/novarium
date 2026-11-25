// 마법·아이템 표시 이름 (server V4 시드·docs/03 §4.1, §7.1과 같은 코드). 수치는 서버만 가진다.
export const SPELL_NAMES: Readonly<Record<string, string>> = {
  FIRE_1: '불씨 튕기기',
  FIRE_2: '화염구',
  FIRE_3: '불꽃 회오리',
  FROST_1: '서리 숨결',
  FROST_2: '얼음 창',
  FROST_3: '서리 폭발',
  // 펫 스킬 (docs/03 §6.4)
  FLAME_CLAW: '불꽃 할퀴기',
  FROST_FEATHER: '서리 깃털',
};

export const ITEM_NAMES: Readonly<Record<string, string>> = {
  HP_POTION: '체력 물약',
  MP_POTION: '마력 물약',
  STAFF_APPRENTICE: '견습 지팡이',
  STAFF_OAK: '참나무 지팡이',
  STAFF_STARLIGHT: '별빛 지팡이',
  PET_FOOD: '펫 먹이',
};

export const spellName = (code: string): string => SPELL_NAMES[code] ?? code;
export const itemName = (code: string): string => ITEM_NAMES[code] ?? code;
