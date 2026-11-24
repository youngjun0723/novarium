import { describe, expect, it } from 'vitest';
import type { MissionInfo, MissionStatus } from '../api';
import { MISSION_CODES, MISSION_TEXT } from '../data/missions';
import { completesByTalk, examReasonText, offerFor, rewardText } from './offer';

function mission(
  code: string,
  status: MissionStatus,
  overrides: Partial<MissionInfo> = {},
): MissionInfo {
  return {
    code,
    seq: 1,
    npcCode: 'principal',
    type: 'TALK',
    target: 'principal',
    status,
    progress: 0,
    count: 1,
    reward: { exp: 0, stardust: 0, credits: 0, promote: false, items: [] },
    ...overrides,
  };
}

describe('offerFor', () => {
  it('보고 가능한 미션을 가장 먼저 제안한다', () => {
    const offer = offerFor('principal', [
      mission('A', 'COMPLETED'),
      mission('B', 'REPORTABLE'),
      mission('C', 'AVAILABLE'),
    ]);
    expect(offer).toMatchObject({ kind: 'report', mission: { code: 'B' } });
  });

  it('그다음은 수락 가능한 미션', () => {
    expect(
      offerFor('principal', [mission('A', 'COMPLETED'), mission('B', 'AVAILABLE')]),
    ).toMatchObject({ kind: 'accept', mission: { code: 'B' } });
  });

  it('진급 시험 미션이 진행 중이면 시험을 제안한다', () => {
    const exam = mission('M_EXAM', 'IN_PROGRESS', { type: 'EXAM', target: null });
    expect(offerFor('principal', [exam])).toMatchObject({ kind: 'exam' });
  });

  it('다른 미션이 진행 중이면 진행 상황만 알려 준다', () => {
    const scout = mission('M_SCOUT', 'IN_PROGRESS', { type: 'KILL', progress: 2, count: 5 });
    expect(offerFor('principal', [scout])).toMatchObject({ kind: 'progress' });
  });

  it('그 NPC의 미션이 아니거나 모두 끝났으면 제안하지 않는다', () => {
    expect(offerFor('dorkan', [mission('A', 'AVAILABLE')])).toEqual({ kind: 'none' });
    expect(offerFor('principal', [mission('A', 'COMPLETED'), mission('B', 'LOCKED')])).toEqual({
      kind: 'none',
    });
  });
});

describe('completesByTalk', () => {
  it('이 NPC와 대화하는 미션이면 수락한 그 자리에서 채울 수 있다', () => {
    expect(completesByTalk(mission('M_WELCOME', 'IN_PROGRESS'), 'principal')).toBe(true);
    expect(completesByTalk(mission('M_WELCOME', 'IN_PROGRESS'), 'dorkan')).toBe(false);
    expect(
      completesByTalk(
        mission('M_SCOUT', 'IN_PROGRESS', { type: 'KILL', target: 'HOME_FIELD' }),
        'principal',
      ),
    ).toBe(false);
  });
});

describe('rewardText', () => {
  it('보상을 한 줄로 (0인 항목은 뺀다)', () => {
    expect(
      rewardText({
        exp: 20,
        stardust: 0,
        credits: 3,
        promote: false,
        items: [{ itemCode: 'HP_POTION', quantity: 3 }],
      }),
    ).toBe('경험치 20 · 학점 3 · 체력 물약 ×3');
    expect(rewardText({ exp: 0, stardust: 0, credits: 5, promote: true, items: [] })).toBe(
      '학점 5 · 2학년 진급',
    );
  });
});

describe('examReasonText', () => {
  it('서버 거절 이유마다 안내가 있다', () => {
    for (const reason of ['YEAR', 'LEVEL', 'MISSION', 'PASSED']) {
      expect(examReasonText(reason)).not.toBe('지금은 시험을 볼 수 없다');
    }
    expect(examReasonText('UNKNOWN')).toBe('지금은 시험을 볼 수 없다');
  });
});

describe('MISSION_TEXT', () => {
  it('서버 시드의 미션 7개 모두 이름·목표·대사가 있다', () => {
    expect(MISSION_CODES).toEqual([
      'M_WELCOME',
      'M_FIRST_LESSON',
      'M_SCOUT',
      'M_OTHER_ELEMENT',
      'M_PET',
      'M_TRAINING',
      'M_EXAM',
    ]);
    for (const code of MISSION_CODES) {
      const text = MISSION_TEXT[code];
      expect(text.title).not.toBe('');
      expect(text.goal).not.toBe('');
      expect(text.accept.length).toBeGreaterThan(0);
      expect(text.report.length).toBeGreaterThan(0);
    }
  });
});
