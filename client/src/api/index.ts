// 앱에서 쓰는 API 함수. 씬은 여기서만 서버를 부른다 (CLAUDE.md: 서버 호출은 src/api를 통해서만).
import { createHttp } from './http';
import { logout } from './logout';
import { createTokenStore } from './tokens';
import type {
  Appearance,
  BattleCommandBody,
  BattleResponse,
  DailyQuests,
  DormPlacementBody,
  DormRoom,
  Element,
  Field,
  InventoryItem,
  LessonResult,
  LessonStart,
  MissionInfo,
  MissionReport,
  PetCare,
  PetInfo,
  PetStat,
  PetTrainResult,
  PurchaseResult,
  QuestClaim,
  RestInfo,
  RestResult,
  ShopCode,
  ShopItem,
  Species,
  SpellInfo,
  Student,
  TokenResponse,
  UseResult,
} from './types';

export { ApiError } from './http';
export type {
  Appearance,
  BattleCommandBody,
  BattleEvent,
  BattleResponse,
  BattleSpell,
  BattleStatus,
  BattleUnit,
  DailyQuests,
  DormFurniture,
  DormPlacement,
  DormPlacementBody,
  DormRoom,
  Element,
  Field,
  Grade,
  InventoryItem,
  ItemTheme,
  ItemType,
  LessonResult,
  LessonStart,
  MissionInfo,
  MissionReport,
  MissionReward,
  MissionStatus,
  MissionType,
  PetCare,
  PetInfo,
  PetStage,
  PetStat,
  PetTrainResult,
  PurchaseResult,
  Quest,
  QuestClaim,
  QuestType,
  RestInfo,
  RestResult,
  ShopCode,
  ShopItem,
  Species,
  SpellInfo,
  Student,
  UseResult,
} from './types';

function safeLocalStorage(): Storage | null {
  try {
    return window.localStorage;
  } catch {
    return null;
  }
}

const tokens = createTokenStore(safeLocalStorage());
// 개발 서버는 vite.config.ts의 프록시로 /api를 백엔드(8080)에 넘긴다
const http = createHttp({ fetch: (input, init) => window.fetch(input, init), tokens });

export const auth = {
  isLoggedIn(): boolean {
    return tokens.get() !== null;
  },

  async signup(email: string, password: string): Promise<void> {
    await http.post('/api/v1/auth/signup', { email, password }, { auth: false });
  },

  async login(email: string, password: string): Promise<void> {
    const res = await http.post<TokenResponse>(
      '/api/v1/auth/login',
      { email, password },
      { auth: false },
    );
    tokens.set({ accessToken: res.accessToken, refreshToken: res.refreshToken });
  },

  /** 이 기기에서 로그아웃: 토큰을 지우고 서버에 리프레시 토큰 폐기를 요청한다 (실패해도 로그아웃됨, M9-1) */
  logout(): Promise<void> {
    return logout(tokens, (path, body) => http.post(path, body, { auth: false }));
  },
};

export const students = {
  me(): Promise<Student> {
    return http.get<Student>('/api/v1/students/me');
  },

  create(name: string, mainElement: Element, appearance: Appearance): Promise<Student> {
    return http.post<Student>('/api/v1/students', { name, mainElement, appearance });
  },

  /** 지팡이 장착 (null = 해제). 레벨·학년 조건은 서버가 확인한다. 응답은 바뀐 학생 정보 */
  equip(itemCode: string | null): Promise<Student> {
    return http.put<Student>('/api/v1/students/me/equipment', { itemCode });
  },
};

export const shops = {
  /** 진열 순서대로 */
  items(shop: ShopCode): Promise<ShopItem[]> {
    return http.get<ShopItem[]>(`/api/v1/shops/${shop}/items`);
  },

  /** 값은 서버가 정한다 (별가루 차감·가방 증가가 한 트랜잭션) */
  purchase(shop: ShopCode, itemCode: string, quantity: number): Promise<PurchaseResult> {
    return http.post<PurchaseResult>(`/api/v1/shops/${shop}/purchase`, { itemCode, quantity });
  },
};

export const inventory = {
  /** 가진 아이템 (0개 제외) */
  list(): Promise<InventoryItem[]> {
    return http.get<InventoryItem[]>('/api/v1/inventory');
  },

  /** 전투 밖에서 학생에게 물약 1개. 회복량은 서버 아이템 데이터 */
  use(itemCode: string): Promise<UseResult> {
    return http.post<UseResult>(`/api/v1/inventory/${encodeURIComponent(itemCode)}/use`, undefined);
  },
};

export const greenhouse = {
  /** 오늘 남은 휴식 횟수와 기력 비용 */
  info(): Promise<RestInfo> {
    return http.get<RestInfo>('/api/v1/students/me/rest');
  },

  /** 쉬기 (30초는 화면 연출 — 서버는 이 요청 한 번에 회복한다) */
  rest(): Promise<RestResult> {
    return http.post<RestResult>('/api/v1/students/me/rest', undefined);
  },
};

export const dorm = {
  /** 내 방 (처음이면 서버가 빈 방을 만든다) */
  room(): Promise<DormRoom> {
    return http.get<DormRoom>('/api/v1/dorm/room');
  },

  /** 배치 전체 저장. 읽었던 version을 함께 보낸다 — 그 사이 다른 곳에서 저장했으면 409. 범위·겹침·보유는 서버가 판정 */
  save(version: number, placements: readonly DormPlacementBody[]): Promise<DormRoom> {
    return http.put<DormRoom>('/api/v1/dorm/room', { version, placements });
  },
};

export const quests = {
  /** 오늘의 퀘스트 (처음 열면 서버가 진행도 0으로 만든다) */
  daily(): Promise<DailyQuests> {
    return http.get<DailyQuests>('/api/v1/quests/daily');
  },

  /** 보상 받기. 완료·날짜·중복 판정과 보너스는 서버가 한다 */
  claim(questId: number): Promise<QuestClaim> {
    return http.post<QuestClaim>(`/api/v1/quests/daily/${questId}/claim`, undefined);
  },
};

export const battles = {
  /** 들판에서 몬스터와 닿았다고 알린다. 몬스터 구성은 서버가 정한다. 진행 중 전투가 있으면 그것을 돌려준다 */
  start(field: Field): Promise<BattleResponse> {
    return http.post<BattleResponse>('/api/v1/battles', { field });
  },

  current(): Promise<BattleResponse> {
    return http.get<BattleResponse>('/api/v1/battles/current');
  },

  /** 명령 하나. body.turn은 서버가 준 턴 번호 (다르면 409 — 같은 명령은 한 번만 반영) */
  command(battleId: number, body: BattleCommandBody): Promise<BattleResponse> {
    return http.post<BattleResponse>(`/api/v1/battles/${battleId}/commands`, body);
  },
};

export const magic = {
  /** 마법 목록 + 배울 조건 + 진행도 */
  spells(): Promise<SpellInfo[]> {
    return http.get<SpellInfo[]>('/api/v1/magic/spells');
  },

  /** 수업 시작 (학점·기력 차감). 진행 중 수업이 있으면 409 LESSON_IN_PROGRESS, details에 그 수업 */
  startLesson(spellCode: string): Promise<LessonStart> {
    return http.post<LessonStart>('/api/v1/lessons', { spellCode });
  },

  /** 결과 제출: 정확도(0~1)만 보낸다. 시간은 서버가 잰다 */
  submitLesson(lessonId: number, accuracy: number): Promise<LessonResult> {
    return http.post<LessonResult>(`/api/v1/lessons/${lessonId}/result`, { accuracy });
  },
};

export const missions = {
  /** 메인 미션 7개 (체인 순서) + 상태·진행도·보상 */
  list(): Promise<MissionInfo[]> {
    return http.get<MissionInfo[]>('/api/v1/missions');
  },

  accept(code: string): Promise<MissionInfo> {
    return http.post<MissionInfo>(`/api/v1/missions/${encodeURIComponent(code)}/accept`, undefined);
  },

  /** 보상은 서버가 정해 지급한다. 응답은 받은 뒤의 학생 수치 */
  report(code: string): Promise<MissionReport> {
    return http.post<MissionReport>(
      `/api/v1/missions/${encodeURIComponent(code)}/report`,
      undefined,
    );
  },
};

export const npcs = {
  /** 대화했다고 기록한다 (대화형 미션 진행). 응답 본문 없음 */
  async talk(code: string): Promise<void> {
    await http.post(`/api/v1/npcs/${encodeURIComponent(code)}/talk`, undefined);
  },
};

export const exams = {
  /** 진급 시험 전투 시작. 진행 중 시험이 있으면 그것. 조건이 안 되면 400 EXAM_NOT_AVAILABLE(details.reason) */
  start(): Promise<BattleResponse> {
    return http.post<BattleResponse>('/api/v1/exams', undefined);
  },
};

export const pets = {
  /** 내 펫 (배고픔은 서버가 지금 시각으로 계산) */
  list(): Promise<PetInfo[]> {
    return http.get<PetInfo[]>('/api/v1/pets');
  },

  /** 돌봄소에서 알 받기 (무료, 종마다 1마리) */
  adopt(species: Species): Promise<PetInfo> {
    return http.post<PetInfo>('/api/v1/pets', { species });
  },

  hatch(id: number): Promise<PetInfo> {
    return http.post<PetInfo>(`/api/v1/pets/${id}/hatch`, undefined);
  },

  /** 먹이 1개 (배고픔 +30, 애정 +2, HP 가득) */
  feed(id: number): Promise<PetCare> {
    return http.post<PetCare>(`/api/v1/pets/${id}/feed`, undefined);
  },

  pat(id: number): Promise<PetCare> {
    return http.post<PetCare>(`/api/v1/pets/${id}/pet`, undefined);
  },

  /** 훈련 (기력 10). 성공 여부·상승량은 서버가 정한다 */
  train(id: number, stat: PetStat): Promise<PetTrainResult> {
    return http.post<PetTrainResult>(`/api/v1/pets/${id}/train`, { stat });
  },

  /** 전투 동행 편성: 보낸 목록으로 통째로 바꾼다 (최대 2마리) */
  setParty(petIds: number[]): Promise<PetInfo[]> {
    return http.put<PetInfo[]>('/api/v1/pets/party', { petIds });
  },
};
