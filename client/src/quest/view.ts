// 퀘스트 게시판 표시 (docs/03 §9.2). 진행도·완료·보상 수치는 모두 서버 값이고, 여기서는 문구만 만든다.
import type { DailyQuests, Quest, QuestType } from '../api';

export const QUEST_NAMES: Readonly<Record<QuestType, string>> = {
  BATTLE_WIN: '전투에서 이기기',
  LESSON: '수업 듣기',
  PET_FEED: '펫에게 먹이 주기',
  REST: '온실 쉼터에서 쉬기',
};

export type QuestState = 'CLAIMED' | 'READY' | 'IN_PROGRESS';

/** 받음 → 받을 수 있음 → 진행 중. 버튼을 켤지 고르는 데만 쓴다 (받기 판정은 서버) */
export function questState(quest: Quest): QuestState {
  if (quest.claimed) return 'CLAIMED';
  return quest.progress >= quest.target ? 'READY' : 'IN_PROGRESS';
}

export function progressText(quest: Quest): string {
  return `${quest.progress}/${quest.target}`;
}

/** 게시판 부엉이 '노트'의 한마디. 말이 짧고 시간 약속에 엄격하다 (docs/02) */
export function owlLine(daily: DailyQuests): string {
  if (daily.allClaimed) return '오늘 몫은 끝. 날이 바뀌면 새로 붙인다.';
  if (daily.quests.some((q) => questState(q) === 'READY')) {
    return '끝낸 건 받아 가라. 날이 바뀌면 못 받는다.';
  }
  const left = daily.quests.filter((q) => !q.claimed).length;
  return `남은 일 ${left}개. 날이 바뀌기 전에.`;
}

export function rewardText(daily: DailyQuests): string {
  const { stardust, credits } = daily.reward;
  return `하나마다 별가루 ${stardust} · 학점 ${credits}, 모두 받으면 별가루 ${daily.bonusStardust} 더`;
}

export function claimText(type: QuestType, bonusStardust: number): string {
  const base = `'${QUEST_NAMES[type]}' 보상을 받았다!`;
  return bonusStardust > 0 ? `${base} 보너스 별가루 ${bonusStardust}까지!` : base;
}
