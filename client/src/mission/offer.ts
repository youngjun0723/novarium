// NPC 대화가 끝난 뒤 무엇을 제안할지 정하는 순수 함수 (Phaser 없이 Vitest).
// 상태·진행도는 서버가 계산한 값을 그대로 쓴다. 여기서는 보여 줄 순서만 정한다.
import type { MissionInfo, MissionReward } from '../api';
import { itemName } from '../data/names';

export type Offer =
  | { kind: 'report'; mission: MissionInfo }
  | { kind: 'accept'; mission: MissionInfo }
  | { kind: 'exam'; mission: MissionInfo }
  | { kind: 'progress'; mission: MissionInfo }
  | { kind: 'none' };

/** 우선순위: 보고 가능 → 수락 가능 → 진급 시험 → 진행 상황. 이 NPC가 맡은 미션만 본다 */
export function offerFor(npcCode: string, missions: readonly MissionInfo[]): Offer {
  const mine = missions.filter((m) => m.npcCode === npcCode);
  const find = (status: MissionInfo['status']) => mine.find((m) => m.status === status);

  const reportable = find('REPORTABLE');
  if (reportable) return { kind: 'report', mission: reportable };
  const available = find('AVAILABLE');
  if (available) return { kind: 'accept', mission: available };
  const inProgress = find('IN_PROGRESS');
  if (inProgress) {
    return inProgress.type === 'EXAM'
      ? { kind: 'exam', mission: inProgress }
      : { kind: 'progress', mission: inProgress };
  }
  return { kind: 'none' };
}

/** "이 NPC와 대화하기" 미션: 수락한 그 대화로 채운다 (서버는 수락 뒤의 대화만 센다) */
export function completesByTalk(mission: MissionInfo, npcCode: string): boolean {
  return mission.type === 'TALK' && mission.target === npcCode;
}

export function rewardText(reward: MissionReward): string {
  const parts: string[] = [];
  if (reward.exp > 0) parts.push(`경험치 ${reward.exp}`);
  if (reward.stardust > 0) parts.push(`별가루 ${reward.stardust}`);
  if (reward.credits > 0) parts.push(`학점 ${reward.credits}`);
  for (const item of reward.items) parts.push(`${itemName(item.itemCode)} ×${item.quantity}`);
  if (reward.promote) parts.push('2학년 진급');
  return parts.join(' · ');
}

const EXAM_REASONS: Readonly<Record<string, string>> = {
  YEAR: '이미 2학년이다',
  LEVEL: 'Lv10이 되면 시험을 볼 수 있다',
  MISSION: '먼저 학교장에게 진급 시험 미션을 받아야 한다',
  PASSED: '이미 합격했다. 학교장에게 보고하자',
};

/** 서버의 EXAM_NOT_AVAILABLE details.reason → 안내 문구 */
export function examReasonText(reason: string | undefined): string {
  return (reason && EXAM_REASONS[reason]) || '지금은 시험을 볼 수 없다';
}

export const STATUS_LABEL: Readonly<Record<MissionInfo['status'], string>> = {
  LOCKED: '잠김',
  AVAILABLE: '받을 수 있음',
  IN_PROGRESS: '진행 중',
  REPORTABLE: '보고 가능',
  COMPLETED: '완료',
};
