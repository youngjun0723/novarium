// NPC와 대사 (docs/02-세계관.md §3). 이름·대사는 모두 오리지널.
// 미션 수락·보고 대사는 data/missions.ts (미션 상태에 따라 ui/missionTalk.ts가 보여 준다).
import type { Appearance, Element, ShopCode } from '../api';
import type { MapId } from './maps';

export interface NpcDef {
  code: string;
  name: string;
  /** 직함 (대화창 이름 옆) */
  title: string;
  map: MapId;
  /** 맵 데이터에서 NPC가 서는 칸의 마커 */
  marker: string;
  appearance: Appearance;
  element: Element;
  lines: readonly string[];
  /** 수호관이면 대화 끝에 이 원소의 강의실로 갈지 묻는다 (docs/03 §4.2) */
  classroom?: Element;
  /** 돌봄소 조교면 대화 끝에 돌봄소로 갈지 묻는다 (docs/03 §6) */
  nursery?: boolean;
  /** 대화 끝에 열 수 있는 상점 (docs/03 §7.2, 서버 shop 코드) */
  shop?: ShopCode;
}

export const NPCS: readonly NpcDef[] = [
  {
    code: 'principal',
    name: '엘로윈 마르',
    title: '학교장',
    map: 'hub',
    marker: 'npc-principal',
    appearance: { skin: 0, hair: 4, outfit: 7 },
    element: 'STORM',
    lines: [
      '어서 오렴. 노바리움에 온 걸 환영한단다.',
      '이 학교에선 네 마을의 마법만이 아니라, 다른 원소도 함께 배운단다.',
      '위쪽 이동문으로 잿불 언덕과 서리호수에 갈 수 있지.',
      '수호관들에게 인사해 두렴. …차가 식기 전에 돌아오고.',
    ],
  },
  {
    code: 'dorkan',
    name: '도르칸',
    title: '잿불 언덕 수호관',
    map: 'ember',
    marker: 'npc-dorkan',
    classroom: 'FIRE',
    shop: 'EMBER_FORGE',
    appearance: { skin: 3, hair: 5, outfit: 1 },
    element: 'FIRE',
    lines: [
      '오! 새 얼굴이군! 잿불 언덕에 잘 왔다!',
      '불 마법은 기세가 반이야. 망설이면 불씨가 꺼진다고!',
      '아래쪽 길 너머 재바람 들판엔 성질 급한 녀석들이 많지.',
      '준비되면 내 강의실로 오라고! 하하!',
    ],
  },
  {
    code: 'seira',
    name: '세이라',
    title: '서리호수 수호관',
    map: 'frost',
    marker: 'npc-seira',
    classroom: 'FROST',
    shop: 'FROST_WORKSHOP',
    appearance: { skin: 6, hair: 4, outfit: 5 },
    element: 'FROST',
    lines: [
      '…서리호수에 온 걸 환영해요.',
      '얼음은 서두르면 금이 가요. 천천히, 정확하게.',
      '얼음안개 물가에 나갈 땐 따뜻하게 입고 가요.',
      '수업은 준비되면 알려 줄게요.',
    ],
  },
  {
    code: 'pippin',
    name: '피핀',
    title: '돌봄소 조교',
    map: 'hub',
    marker: 'npc-pippin',
    nursery: true,
    shop: 'NURSERY',
    appearance: { skin: 1, hair: 2, outfit: 2 },
    element: 'NATURE',
    lines: [
      '앗, 안녕! 난 동물 돌봄소 조교 피핀이야. …앗, 알 바구니 엎을 뻔했다.',
      '여기선 펫 알을 나눠 주고, 먹이랑 훈련도 도와줘.',
      '배고픈 아이는 싸우러 못 나가. 먹이를 주면 기운도 금방 돌아와!',
    ],
  },
  {
    code: 'rosalyn',
    name: '로살린',
    title: '가구점 주인',
    map: 'dorm',
    marker: 'npc-rosalyn',
    shop: 'ROSALYN_FURNITURE',
    appearance: { skin: 2, hair: 3, outfit: 4 },
    element: 'NATURE',
    lines: [
      '어머, 새 얼굴이네! 기숙사 별채에 온 걸 환영해. 난 로살린, 가구점 주인이야.',
      '방은 사는 사람을 닮는대. 러그 하나만 깔아도 분위기가 확 달라진다니까?',
      '네 방은 위쪽 벽, 왼쪽에서 두 번째 문이야. 가구를 사면 방에서 마음대로 놓아 봐!',
      '아, 불·서리 깃발은 마을 상점에 있어. 나무·폭풍 깃발은 여기서!',
    ],
  },
];
