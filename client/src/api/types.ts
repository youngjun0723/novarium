// 서버 DTO와 같은 모양 (server/.../dto)

export type Element = 'FIRE' | 'FROST' | 'NATURE' | 'STORM';

export interface Appearance {
  skin: number;
  hair: number;
  outfit: number;
}

export interface Student {
  id: number;
  name: string;
  mainElement: Element;
  appearance: Appearance;
  stardust: number;
  energy: number;
  maxEnergy: number;
  /** 다음 기력 회복 시각 (ISO). 가득 찼으면 null */
  nextEnergyAt: string | null;
  level: number;
  exp: number;
  /** 다음 레벨까지 필요한 경험치. 레벨 상한이면 null */
  expToNext: number | null;
  /** 학년 */
  year: number;
  /** 학점 (마법 수업 비용) */
  credits: number;
  hp: number;
  mp: number;
  stats: { maxHp: number; maxMp: number; atk: number; mag: number; def: number; spd: number };
}

export interface TokenResponse {
  tokenType: string;
  accessToken: string;
  expiresIn: number;
  refreshToken: string;
}
