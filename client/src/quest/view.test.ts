import { describe, expect, it } from 'vitest';
import type { DailyQuests, Quest, QuestType } from '../api';
import { claimText, owlLine, progressText, QUEST_NAMES, questState, rewardText } from './view';

const quest = (over: Partial<Quest> = {}): Quest => ({
  id: 1,
  type: 'BATTLE_WIN',
  target: 3,
  progress: 0,
  claimed: false,
  ...over,
});

const daily = (quests: Quest[], allClaimed = false): DailyQuests => ({
  day: '2026-11-25',
  quests,
  reward: { stardust: 15, credits: 1 },
  bonusStardust: 30,
  allClaimed,
});

describe('퀘스트 게시판 표시', () => {
  it('서버 퀘스트 종류마다 이름이 있다', () => {
    const types: QuestType[] = ['BATTLE_WIN', 'LESSON', 'PET_FEED', 'REST'];
    for (const t of types) expect(QUEST_NAMES[t]).toBeTruthy();
  });

  it('진행도는 서버 값 그대로 n/목표', () => {
    expect(progressText(quest({ progress: 2, target: 3 }))).toBe('2/3');
  });

  it('받음 → 받을 수 있음 → 진행 중 순으로 상태를 정한다', () => {
    expect(questState(quest({ progress: 3, claimed: true }))).toBe('CLAIMED');
    expect(questState(quest({ progress: 3 }))).toBe('READY');
    expect(questState(quest({ progress: 1 }))).toBe('IN_PROGRESS');
  });

  it('노트는 남은 일에 맞춰 짧게 말한다', () => {
    const done = quest({ progress: 3, claimed: true });
    expect(owlLine(daily([done, done, done], true))).toContain('끝');
    expect(owlLine(daily([quest({ progress: 3 }), quest()]))).toContain('받아');
    expect(owlLine(daily([quest(), quest()]))).toContain('2개');
    // 받은 건 빼고 남은 것만 센다
    expect(owlLine(daily([done, quest(), quest()]))).toContain('남은 일 2개');
  });

  it('보상 안내는 서버가 준 수치로 쓴다', () => {
    const text = rewardText(daily([]));
    expect(text).toContain('15');
    expect(text).toContain('1');
    expect(text).toContain('30');
  });

  it('보너스가 붙은 수령이면 보너스를 함께 알린다', () => {
    expect(claimText('LESSON', 0)).not.toContain('보너스');
    expect(claimText('LESSON', 30)).toContain('보너스 별가루 30');
  });
});
