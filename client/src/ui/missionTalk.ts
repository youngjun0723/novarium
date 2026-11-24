// NPC 대화가 끝난 뒤의 미션 패널: 수락 · 보고(보상) · 진급 시험 · 진행 상황.
// 판단은 서버 상태 + mission/offer.ts, 이 파일은 패널을 그리고 API를 부른다.
import Phaser from 'phaser';
import {
  ApiError,
  exams,
  missions,
  npcs,
  type BattleResponse,
  type MissionInfo,
  type MissionReport,
} from '../api';
import { missionText } from '../data/missions';
import type { NpcDef } from '../data/npcs';
import {
  completesByTalk,
  examReasonText,
  offerFor,
  rewardText,
  type Offer,
} from '../mission/offer';
import { Panel } from './overlay';

/** 대화 기록·미션 조회가 이보다 오래 걸리면 미션 없이 진행한다 */
const START_TIMEOUT_MS = 8000;

export interface MissionTalkHooks {
  /** 패널을 모두 닫고 다시 걸을 수 있게 */
  done(): void;
  /** 미션 제안이 없을 때 (수호관이면 강의실 안내로) */
  nothing(): void;
  /** 진급 시험 전투가 시작됐다 */
  examStarted(battle: BattleResponse): void;
  /** 보상으로 학생 수치가 바뀌었다 (HUD 다시 읽기) */
  studentChanged(): void;
  /** 401: 다시 로그인 */
  authLost(): void;
  /** 이 씬이 아직 살아 있는지 (늦은 응답 무시) */
  alive(): boolean;
}

export class MissionTalk {
  private readonly scene: Phaser.Scene;
  private readonly npc: NpcDef;
  private readonly hooks: MissionTalkHooks;
  private panel: Panel | null = null;

  constructor(scene: Phaser.Scene, npc: NpcDef, hooks: MissionTalkHooks) {
    this.scene = scene;
    this.npc = npc;
    this.hooks = hooks;
  }

  /**
   * 대화를 기록하고 미션을 다시 읽어 제안한다. 기다리는 동안 "…"을 띄우고,
   * 서버가 응답하지 않으면 START_TIMEOUT_MS 뒤 미션 없이 진행한다 (플레이어가 멈춰 있지 않게).
   */
  async start(): Promise<void> {
    const waiting = new Panel(this.scene, 'plain place-name');
    waiting.add('p', { textContent: '…' });
    this.panel = waiting;
    let settled = false;
    const timer = this.scene.time.delayedCall(START_TIMEOUT_MS, () => {
      if (settled || !this.hooks.alive()) return;
      settled = true;
      this.close();
      this.hooks.nothing();
    });
    try {
      await npcs.talk(this.npc.code);
      const list = await missions.list();
      if (settled || !this.hooks.alive()) return;
      settled = true;
      timer.remove();
      this.show(offerFor(this.npc.code, list));
    } catch (error) {
      if (settled) return;
      settled = true;
      timer.remove();
      this.close();
      this.fail(error, () => this.hooks.nothing());
    }
  }

  private async refresh(): Promise<void> {
    const list = await missions.list();
    if (!this.hooks.alive()) return;
    this.show(offerFor(this.npc.code, list));
  }

  private show(offer: Offer): void {
    this.close();
    switch (offer.kind) {
      case 'none':
        this.hooks.nothing();
        return;
      case 'progress':
        this.progress(offer.mission);
        return;
      case 'accept':
        this.accept(offer.mission);
        return;
      case 'report':
        this.report(offer.mission);
        return;
      case 'exam':
        this.exam(offer.mission);
        return;
    }
  }

  /** 새 패널을 연다. 한 번에 하나만: 이전 패널(예: 보고 → 결과)은 먼저 닫는다 */
  private open(mission: MissionInfo, lines: readonly string[]): Panel {
    this.close();
    const panel = new Panel(this.scene, 'center mission');
    this.panel = panel;
    const text = missionText(mission.code);
    panel.add('p', { className: 'sub', textContent: `${this.npc.name}` });
    for (const line of lines) panel.add('p', { textContent: line });
    panel.add('p', { className: 'mission-title', textContent: `「${text.title}」 ${text.goal}` });
    return panel;
  }

  private progress(mission: MissionInfo): void {
    const panel = this.open(mission, ['조건을 채우면 다시 오렴.']);
    panel.add('p', {
      className: 'dim',
      textContent: `진행 ${mission.progress} / ${mission.count}`,
    });
    panel.button('알겠어요', () => this.finish(), 'primary');
  }

  private accept(mission: MissionInfo): void {
    const panel = this.open(mission, missionText(mission.code).accept);
    panel.add('p', { className: 'dim', textContent: `보상: ${rewardText(mission.reward)}` });
    const message = panel.message();
    const row = panel.add('div', { className: 'row' });
    // 수락은 됐는데 뒤의 대화 기록이 실패했으면, 다시 누를 때 수락은 건너뛴다 (이미 받은 미션 409 방지)
    let accepted: MissionInfo | null = null;
    const yes = panel.button(
      '받기',
      () =>
        this.busy(
          [yes, no],
          async () => {
            accepted ??= await missions.accept(mission.code);
            if (!this.hooks.alive()) return;
            if (completesByTalk(accepted, this.npc.code)) {
              // "이 NPC와 이야기하기"는 지금 이 대화로 채운다 (서버는 수락 뒤의 대화만 센다)
              await npcs.talk(this.npc.code);
              await this.refresh();
              return;
            }
            this.notice(`미션을 받았다: ${missionText(mission.code).title}`);
          },
          message,
        ),
      'primary',
      row,
    );
    const no = panel.button('다음에', () => this.finish(), '', row);
  }

  private report(mission: MissionInfo): void {
    const panel = this.open(mission, ['잘 해냈구나. 이야기를 들려주렴.']);
    panel.add('p', { className: 'dim', textContent: `보상: ${rewardText(mission.reward)}` });
    const message = panel.message();
    const row = panel.add('div', { className: 'row' });
    const button = panel.button(
      '보고하기',
      () =>
        this.busy(
          [button, later],
          async () => {
            const result = await missions.report(mission.code);
            if (!this.hooks.alive()) return;
            this.hooks.studentChanged();
            this.result(mission, result);
          },
          message,
        ),
      'primary',
      row,
    );
    // 실패해도 빠져나갈 수 있게 (응답이 끊겨 이미 보고된 경우 등은 다시 말을 걸면 서버 상태로 다시 보인다)
    const later = panel.button('다음에', () => this.finish(), '', row);
  }

  private result(mission: MissionInfo, result: MissionReport): void {
    const panel = this.open(mission, missionText(mission.code).report);
    panel.add('p', { className: 'sub', textContent: `받았다: ${rewardText(mission.reward)}` });
    if (result.levelsGained > 0) {
      panel.add('p', { className: 'sub', textContent: `레벨이 올랐다! Lv${result.level}` });
    }
    if (mission.reward.promote) {
      panel.add('p', { className: 'sub', textContent: `${result.schoolYear}학년이 되었다!` });
    }
    const message = panel.message();
    // 다음 미션이 열렸을 수 있으니 이어서 제안한다
    const row = panel.add('div', { className: 'row' });
    const button = panel.button(
      '확인',
      () => this.busy([button, close], () => this.refresh(), message),
      'primary',
      row,
    );
    const close = panel.button('닫기', () => this.finish(), '', row);
  }

  private exam(mission: MissionInfo): void {
    const panel = this.open(mission, ['준비가 됐다면 시험을 시작하마. 도망칠 수는 없단다.']);
    const message = panel.message();
    const row = panel.add('div', { className: 'row' });
    const go = panel.button(
      '시험 보기',
      () =>
        this.busy(
          [go, later],
          async () => {
            try {
              const battle = await exams.start();
              if (!this.hooks.alive()) return;
              this.close();
              this.hooks.examStarted(battle);
            } catch (error) {
              if (error instanceof ApiError && error.code === 'EXAM_NOT_AVAILABLE') {
                const reason = error.details['reason'];
                message.show(examReasonText(typeof reason === 'string' ? reason : undefined));
                return;
              }
              throw error;
            }
          },
          message,
        ),
      'primary',
      row,
    );
    const later = panel.button('다음에', () => this.finish(), '', row);
  }

  /** 버튼을 잠그고 요청한다. 실패하면 패널 안에 이유를 보이고 다시 누를 수 있게 */
  private busy(
    buttons: HTMLButtonElement[],
    work: () => Promise<void>,
    message: { show(text: string): void },
  ): void {
    if (buttons.some((b) => b.disabled)) return;
    for (const b of buttons) b.disabled = true;
    work()
      .catch((error: unknown) => {
        if (!this.hooks.alive()) return;
        if (error instanceof ApiError && error.status === 401) {
          this.hooks.authLost();
          return;
        }
        message.show(error instanceof ApiError ? error.message : '요청하지 못했습니다');
      })
      .finally(() => {
        for (const b of buttons) b.disabled = false;
      });
  }

  private fail(error: unknown, otherwise: () => void): void {
    if (!this.hooks.alive()) return;
    if (error instanceof ApiError && error.status === 401) {
      this.hooks.authLost();
      return;
    }
    // 미션을 못 읽어도 걸을 수는 있어야 한다
    otherwise();
  }

  private notice(text: string): void {
    this.close();
    const panel = new Panel(this.scene, 'center mission');
    this.panel = panel;
    panel.add('p', { textContent: text });
    panel.button('확인', () => this.finish(), 'primary');
  }

  private finish(): void {
    this.close();
    this.hooks.done();
  }

  private close(): void {
    this.panel?.root.remove();
    this.panel = null;
  }
}
