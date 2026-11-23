// 몬스터 표시 이름 (server V4 시드·docs/03 §3.2와 같은 코드). 수치는 서버만 가진다.
export const MONSTER_NAMES: Readonly<Record<string, string>> = {
  EMBER_NEWT: '불씨 도롱뇽',
  ASH_BAT: '재먼지 박쥐',
  LAVA_SNAIL: '용암 달팽이',
  CINDER_GOLEM: '숯불 골렘',
  SNOW_HARE: '눈뭉치 토끼',
  ICICLE_BAT: '고드름 박쥐',
  FROST_WOLF: '서리 늑대',
  GLACIER_BEAR: '빙하 곰',
};

export const monsterName = (code: string): string => MONSTER_NAMES[code] ?? code;
