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
}

export interface TokenResponse {
  tokenType: string;
  accessToken: string;
  expiresIn: number;
  refreshToken: string;
}
