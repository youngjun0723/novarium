// 메인 미션 표시용 글 (docs/03-시스템설계.md §9.1). 조건·진행도·보상 수치는 서버만 가진다.
// 대사는 모두 오리지널 (docs/07-IP가이드.md).

export const MISSION_CODES = [
  'M_WELCOME',
  'M_FIRST_LESSON',
  'M_SCOUT',
  'M_OTHER_ELEMENT',
  'M_PET',
  'M_TRAINING',
  'M_EXAM',
] as const;

export type MissionCode = (typeof MISSION_CODES)[number];

export interface MissionText {
  title: string;
  /** 목록에 보이는 완료 조건 */
  goal: string;
  /** 수락을 권할 때 NPC 대사 */
  accept: readonly string[];
  /** 보고받을 때 NPC 대사 */
  report: readonly string[];
}

export const MISSION_TEXT: Readonly<Record<MissionCode, MissionText>> = {
  M_WELCOME: {
    title: '입학 인사',
    goal: '학교장과 이야기하기',
    accept: ['정식으로 인사를 나눠 볼까? 노바리움의 학생이 된 걸 축하한단다.'],
    report: ['입학 선물이란다. 물약은 들판에서 아껴 쓰렴.'],
  },
  M_FIRST_LESSON: {
    title: '첫 수업',
    goal: '강의실에서 수업 한 번 듣기',
    accept: ['수호관들의 강의실에 가 보렴. 룬을 한 번 그려 보는 것부터 시작이란다.'],
    report: ['첫 룬은 어땠니? 손이 기억할 때까지 그려 보는 거란다. 이 지팡이를 쓰렴.'],
  },
  M_SCOUT: {
    title: '들판 정찰',
    goal: '출신 마을 들판에서 몬스터 5마리 쓰러뜨리기',
    accept: ['고향 마을 아래 들판이 요즘 소란스럽다는구나. 다섯 마리만 얌전히 만들어 주렴.'],
    report: ['들판이 한결 조용해졌다더구나. 수고했단다.'],
  },
  M_OTHER_ELEMENT: {
    title: '다른 원소 배우기',
    goal: '다른 원소의 1단계 마법 익히기',
    accept: ['네 마을의 마법만으론 부족할 때가 온단다. 다른 수호관에게도 배워 보렴.'],
    report: ['두 가지 원소를 쥔 손은 쉽게 흔들리지 않지. 잘했단다.'],
  },
  M_PET: {
    title: '첫 펫',
    goal: '돌봄소에서 알을 받아 부화시키기',
    accept: ['함께 싸울 친구가 있으면 좋겠구나. 돌봄소에 가 보렴. (돌봄소는 아직 준비 중)'],
    report: ['귀여운 녀석이구나! 먹이를 잘 챙겨 주렴.'],
  },
  M_TRAINING: {
    title: '실전 훈련',
    goal: '펫과 함께 전투에서 10번 이기기',
    accept: ['펫과 호흡을 맞춰 보렴. 함께 열 번 이기고 오너라.'],
    report: ['서로를 믿는 눈빛이 보이는구나. 이제 시험을 볼 때가 됐단다.'],
  },
  M_EXAM: {
    title: '진급 시험',
    goal: 'Lv10이 되어 고향 들판의 시험 몬스터 이기기',
    accept: ['1학년의 마지막 관문이란다. Lv10이 되면 나에게 와서 시험을 청하렴.'],
    report: ['합격이다! 오늘부터 너는 노바리움의 2학년이란다.'],
  },
};

export function missionText(code: string): MissionText {
  return (
    (MISSION_TEXT as Readonly<Record<string, MissionText>>)[code] ?? {
      title: code,
      goal: '',
      accept: ['새 미션이 있단다.'],
      report: ['수고했단다.'],
    }
  );
}
