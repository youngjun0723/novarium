// 퀘스트 게시판 패널 (docs/03 §9.2). 목록·진행도·받기 판정은 서버가 한다.
// 받기 버튼은 서버가 완료라고 준 퀘스트에만 켜고, 받은 뒤·실패한 뒤에는 목록을 서버에서 다시 읽는다.
import Phaser from 'phaser';
import { ApiError, quests, type DailyQuests, type Quest } from '../api';
import type { TitleData } from '../scenes/TitleScene';
import {
  claimText,
  owlLine,
  progressText,
  QUEST_NAMES,
  questState,
  rewardText,
} from '../quest/view';
import { busy, Panel, type Message } from './overlay';

export interface QuestPanelHooks {
  /** 별가루·학점이 바뀌었다 (HUD 다시 읽기) */
  changed: () => void;
  closed: () => void;
}

export class QuestPanel {
  private readonly scene: Phaser.Scene;
  private readonly panel: Panel;
  private readonly hooks: QuestPanelHooks;
  private readonly line: HTMLParagraphElement;
  private readonly reward: HTMLParagraphElement;
  private readonly list: HTMLUListElement;
  private readonly message: Message;
  private readonly buttons: HTMLButtonElement[] = [];

  constructor(scene: Phaser.Scene, hooks: QuestPanelHooks) {
    this.scene = scene;
    this.hooks = hooks;
    this.panel = new Panel(scene, 'center quests');
    this.panel.add('p', { className: 'sub', textContent: '오늘의 퀘스트' });
    this.line = this.panel.add('p', { textContent: '불러오는 중…' });
    this.list = this.panel.add('ul');
    this.reward = this.panel.add('p', { className: 'dim' });
    this.message = this.panel.message();
    this.panel.button('닫기', () => this.close(), 'small');
  }

  /** 씬이 끝났거나 이미 닫혔으면 늦게 온 응답은 버린다 */
  private get open(): boolean {
    return this.panel.root.isConnected;
  }

  close(): void {
    if (!this.open) return;
    this.panel.root.remove();
    this.hooks.closed();
  }

  /** 서버 목록으로 다시 그린다. 그렸으면 true */
  async load(): Promise<boolean> {
    try {
      const daily = await quests.daily();
      if (!this.open) return false;
      this.render(daily);
      return true;
    } catch (error) {
      if (this.open) this.fail(error, '게시판을 읽지 못했어요');
      return false;
    }
  }

  private render(daily: DailyQuests): void {
    this.line.textContent = `노트: ${owlLine(daily)}`;
    this.reward.textContent = rewardText(daily);
    this.list.replaceChildren();
    this.buttons.length = 0;
    for (const quest of daily.quests) this.row(quest);
  }

  private row(quest: Quest): void {
    const li = this.panel.add('li', { className: 'row' }, this.list);
    this.panel.add('span', { textContent: QUEST_NAMES[quest.type] }, li);
    this.panel.add('span', { className: 'dim', textContent: progressText(quest) }, li);
    const state = questState(quest);
    if (state === 'READY') {
      const button = this.panel.button('받기', () => void this.claim(quest), 'small primary', li);
      this.buttons.push(button);
    } else {
      const text = state === 'CLAIMED' ? '받음' : '진행 중';
      this.panel.add('span', { className: 'dim', textContent: text }, li);
    }
  }

  private async claim(quest: Quest): Promise<void> {
    this.message.clear();
    try {
      const r = await busy(this.buttons, () => quests.claim(quest.id));
      if (!this.open) return;
      this.hooks.changed();
      const text = claimText(quest.type, r.bonusStardust);
      // 받기는 끝났다 — 목록을 못 읽었어도 받은 사실은 알린다
      if (await this.load()) this.message.show(text, 'info');
      else if (this.open) this.message.show(`${text} (목록을 다시 읽지 못했어요)`, 'info');
    } catch (error) {
      if (!this.open) return;
      this.fail(error, '받지 못했어요');
      // 날이 바뀌었거나 이미 받았거나, 응답만 잃었을 수도 있다(서버는 지급함) → 지금 서버 목록으로 다시 그린다
      if (error instanceof ApiError && error.status === 401) return;
      if (await this.load()) this.hooks.changed();
    }
  }

  private fail(error: unknown, fallback: string): void {
    if (error instanceof ApiError && error.status === 401) {
      this.scene.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
      return;
    }
    if (error instanceof ApiError) this.message.showError(error);
    else this.message.show(fallback);
  }
}
