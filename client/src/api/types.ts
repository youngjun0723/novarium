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
  /** 장착한 지팡이 (없으면 생략). stats.mag에 이미 반영돼 있다 */
  staffItemCode?: string;
}

export interface TokenResponse {
  tokenType: string;
  accessToken: string;
  expiresIn: number;
  refreshToken: string;
}

// ---- 전투 (server/.../battle/dto/BattleResponse) ----

export type Field = 'ASHWIND_PLAINS' | 'FROSTMIST_SHORE';
export type BattleStatus = 'ONGOING' | 'WON' | 'LOST' | 'FLED';

export interface BattleSpell {
  code: string;
  element: Element;
  target: 'SINGLE' | 'ALL';
  mpCost: number;
  cooldownLeft: number;
}

export interface BattleUnit {
  id: number;
  side: 'ALLY' | 'ENEMY';
  kind: 'STUDENT' | 'PET' | 'MONSTER';
  /** 학생 이름 / 펫 종 / 몬스터 코드 */
  code: string;
  element: Element | null;
  hp: number;
  maxHp: number;
  mp: number;
  maxMp: number;
  gauge: number;
  guarding: boolean;
  alive: boolean;
  spells: BattleSpell[];
}

/** 이벤트 한 건. type에 따라 채워지는 필드가 다르다 */
export interface BattleEvent {
  type: 'HIT' | 'SPELL_CAST' | 'ITEM_USED' | 'WAITED' | 'FLEE' | 'DEFEATED' | 'ENDED';
  actor?: number;
  target?: number;
  spellCode?: string;
  damage?: number;
  elementPct?: number;
  guarded?: boolean;
  hpLeft?: number;
  mpCost?: number;
  itemCode?: string;
  hpHealed?: number;
  mpRestored?: number;
  chancePct?: number;
  success?: boolean;
  status?: BattleStatus;
}

export interface BattleResponse {
  id: number;
  /** 이 전투의 들판 (진급 시험이면 없음) */
  field: Field | null;
  /** 도망 가능 여부 (진급 시험·보스전은 false) */
  fleeable: boolean;
  status: BattleStatus;
  turn: number;
  /** 명령을 기다리는 아군 유닛. 끝났으면 없음 */
  actorId?: number;
  units: BattleUnit[];
  events: BattleEvent[];
  rewards?: { exp: number; stardust: number; items: string[] };
  levelsGained?: number;
  /** 동행 펫 종 → 오른 레벨 수 (끝났고 동행 펫이 있을 때만) */
  petLevelsGained?: Record<string, number>;
}

export interface BattleCommandBody {
  turn: number;
  /** 지금 차례인 아군 유닛 id */
  actor: number | undefined;
  action: 'ATTACK' | 'SPELL' | 'ITEM' | 'WAIT' | 'FLEE';
  spellCode?: string;
  itemCode?: string;
  target?: number;
}

// ---- 마법·수업 (server/.../magic/dto/MagicDtos) ----

export interface SpellInfo {
  code: string;
  name: string;
  element: Element;
  tier: number;
  target: 'SINGLE' | 'ALL';
  power: number;
  mpCost: number;
  reqYear: number;
  reqLevel: number;
  reqSpellCode?: string;
  progress: number;
  required: number;
  learned: boolean;
  /** 지금 수업을 시작할 수 있는지 */
  available: boolean;
  /** 배울 수 없는 이유 (익혔거나 배울 수 있으면 없음) */
  unavailableReason?: 'YEAR' | 'LEVEL' | 'PREREQUISITE';
  creditCost: number;
  energyCost: number;
}

export interface LessonStart {
  id: number;
  spellCode: string;
  startedAt: string;
  /** 이때까지 결과를 내야 한다 (서버 시계) */
  expiresAt: string;
  credits: number;
  energy: number;
}

export type Grade = 'S' | 'A' | 'B' | 'C';

export interface LessonResult {
  grade: Grade;
  /** 실제로 오른 진행도 */
  gained: number;
  progress: number;
  required: number;
  learned: boolean;
  newlyLearned: boolean;
}

// ---- 미션 (server/.../mission/dto/MissionDtos) ----

export type MissionStatus = 'LOCKED' | 'AVAILABLE' | 'IN_PROGRESS' | 'REPORTABLE' | 'COMPLETED';
export type MissionType = 'TALK' | 'LESSON' | 'LEARN' | 'KILL' | 'WIN' | 'HATCH' | 'EXAM';

export interface MissionReward {
  exp: number;
  stardust: number;
  credits: number;
  /** 2학년 진급 */
  promote: boolean;
  items: { itemCode: string; quantity: number }[];
}

export interface MissionInfo {
  code: string;
  seq: number;
  /** 수락·보고하는 NPC (src/data/npcs.ts의 code) */
  npcCode: string;
  type: MissionType;
  /** 조건 대상 (TALK이면 NPC 코드) */
  target: string | null;
  status: MissionStatus;
  progress: number;
  count: number;
  reward: MissionReward;
}

export interface MissionReport {
  mission: MissionInfo;
  levelsGained: number;
  level: number;
  exp: number;
  schoolYear: number;
  stardust: number;
  credits: number;
}

// ---- 펫 (server/.../pet/dto/PetDtos) ----

export type Species = 'PIKO' | 'MOCHI';
export type PetStage = 'EGG' | 'BABY' | 'ADULT';
export type PetStat = 'STR' | 'AGI' | 'MAG';

export interface PetInfo {
  id: number;
  species: Species;
  element: Element;
  stage: PetStage;
  /** 서버가 지금 시각으로 계산한 값 */
  hunger: number;
  affection: number;
  str: number;
  agi: number;
  mag: number;
  level: number;
  exp: number;
  hp: number;
  /** 전투 능력치 변환값 */
  stats: { maxHp: number; maxMp: number; atk: number; mag: number; def: number; spd: number };
  inParty: boolean;
  obtainedAt: string;
  /** 알이면 부화할 수 있는 시각 (서버 시계) */
  hatchAt?: string | null;
  /** 알이면 서버 시계로 부화까지 남은 초 (받은 순간부터 센다 — 기기 시계와 무관) */
  secondsToHatch?: number | null;
  patsLeft: number;
}

export interface PetCare {
  pet: PetInfo;
  grewUp: boolean;
  /** 먹이를 줬으면 남은 먹이 수 */
  foodLeft?: number | null;
}

export interface PetTrainResult {
  pet: PetInfo;
  success: boolean;
  stat: PetStat;
  gained: number;
  grewUp: boolean;
  /** 학생의 남은 기력 */
  energy: number;
}

// ---- 아이템·상점·가방·쉼터 (server/.../shop·inventory·greenhouse/dto) ----

export type ItemType = 'CONSUMABLE' | 'STAFF' | 'FOOD' | 'FURNITURE';

/** 가구 테마 (서버 ItemTheme). 가구가 아니면 COMMON */
export type ItemTheme = 'COMMON' | 'FIRE' | 'FROST' | 'NATURE' | 'STORM';
export type ShopCode = 'EMBER_FORGE' | 'FROST_WORKSHOP' | 'NURSERY' | 'ROSALYN_FURNITURE';

export interface ShopItem {
  code: string;
  name: string;
  type: ItemType;
  price: number;
  healHp: number;
  healMp: number;
  magBonus: number;
  reqLevel: number;
  reqYear: number;
  /** 가구 크기(칸, 회전 0도 기준). 가구가 아니면 1×1 */
  width: number;
  height: number;
  theme: ItemTheme;
}

export interface PurchaseResult {
  itemCode: string;
  /** 이번에 산 개수 */
  quantity: number;
  /** 산 뒤 가진 개수 */
  owned: number;
  stardust: number;
}

/** 방에 놓인 가구. width·height는 회전 0도 기준 크기 */
export interface DormPlacement {
  itemCode: string;
  name: string;
  x: number;
  y: number;
  rotation: number;
  width: number;
  height: number;
}

/** 가진 가구 (가방 개수와 그중 방에 놓은 수 — 놓아도 가방에서 줄지 않는다) */
export interface DormFurniture {
  itemCode: string;
  name: string;
  width: number;
  height: number;
  theme: ItemTheme;
  owned: number;
  placed: number;
}

/** 내 방 (M7-5a). version은 저장할 때 돌려보낸다 (다르면 409) */
export interface DormRoom {
  width: number;
  height: number;
  version: number;
  placements: DormPlacement[];
  furniture: DormFurniture[];
}

/** 저장할 배치 하나. (x, y)는 왼쪽 위 칸, rotation 0·90·180·270 */
export interface DormPlacementBody {
  itemCode: string;
  x: number;
  y: number;
  rotation: number;
}

export interface InventoryItem {
  itemCode: string;
  name: string;
  type: ItemType;
  quantity: number;
}

/** 전투 밖 물약 사용 결과 */
export interface UseResult {
  itemCode: string;
  left: number;
  hp: number;
  mp: number;
  hpHealed: number;
  mpRestored: number;
}

export interface RestInfo {
  restsLeft: number;
  energyCost: number;
}

export interface RestResult {
  hp: number;
  mp: number;
  energy: number;
  restsLeft: number;
}

/** 일일 퀘스트 종류 (서버 QuestType) */
export type QuestType = 'BATTLE_WIN' | 'LESSON' | 'PET_FEED' | 'REST';

export interface Quest {
  id: number;
  type: QuestType;
  target: number;
  progress: number;
  claimed: boolean;
}

/** 오늘의 퀘스트. day는 서버 기준 날짜(04시 KST에 바뀜), 보상 수치도 서버 값 */
export interface DailyQuests {
  day: string;
  quests: Quest[];
  reward: { stardust: number; credits: number };
  bonusStardust: number;
  allClaimed: boolean;
}

/** 받기 결과. bonusStardust는 이 수령에 붙은 보너스 (없으면 0) */
export interface QuestClaim {
  quest: Quest;
  stardust: number;
  credits: number;
  bonusStardust: number;
}
