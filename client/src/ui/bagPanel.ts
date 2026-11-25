// 가방 패널 (docs/03 §7): 지팡이 장착·해제, 전투 밖 물약 사용. 조건(레벨·학년)·회복량·개수는 서버가 판정한다.
import Phaser from 'phaser';
import { ApiError, inventory, students, type InventoryItem, type Student } from '../api';
import type { TitleData } from '../scenes/TitleScene';
import { bagActions } from '../shop/view';
import { busy, Panel, type Message } from './overlay';

export interface BagPanelHooks {
  /** 학생 수치(HP·MP·마력)가 바뀌었다 (HUD 다시 읽기) */
  changed: () => void;
  closed: () => void;
}

export class BagPanel {
  private readonly scene: Phaser.Scene;
  private readonly panel: Panel;
  private readonly hooks: BagPanelHooks;
  private readonly summary: HTMLParagraphElement;
  private readonly list: HTMLUListElement;
  private readonly message: Message;
  private student: Student | null = null;
  private items: InventoryItem[] = [];
  private buttons: HTMLButtonElement[] = [];
  private working = false;

  constructor(scene: Phaser.Scene, hooks: BagPanelHooks) {
    this.scene = scene;
    this.hooks = hooks;
    this.panel = new Panel(scene, 'center bag');
    this.panel.add('p', { className: 'sub', textContent: '가방' });
    this.summary = this.panel.add('p', { className: 'dim', textContent: '불러오는 중…' });
    this.list = this.panel.add('ul');
    this.message = this.panel.message();
    this.panel.button('닫기', () => this.close(), 'small');
  }

  get open(): boolean {
    return this.panel.root.isConnected;
  }

  close(): void {
    if (!this.open) return;
    this.panel.root.remove();
    this.hooks.closed();
  }

  async load(): Promise<void> {
    try {
      const [me, items] = await Promise.all([students.me(), inventory.list()]);
      if (!this.open) return;
      this.student = me;
      this.items = items;
      this.render();
    } catch (error) {
      if (!this.open) return;
      this.fail(error, '가방을 열지 못했어요');
    }
  }

  private render(): void {
    const s = this.student;
    if (!s) return;
    this.summary.textContent = `HP ${s.hp}/${s.stats.maxHp} · MP ${s.mp}/${s.stats.maxMp} · 마력 ${s.stats.mag}`;
    this.list.replaceChildren();
    this.buttons = [];
    if (this.items.length === 0) {
      this.panel.add('li', { className: 'dim', textContent: '비어 있어요' }, this.list);
    }
    for (const item of this.items) {
      const li = this.panel.add('li', { className: 'row' }, this.list);
      const equipped = s.staffItemCode === item.itemCode;
      this.panel.add(
        'span',
        { textContent: `${item.name} ×${item.quantity}${equipped ? ' (장착 중)' : ''}` },
        li,
      );
      const a = bagActions(item, s);
      if (a.equip === 'equip') {
        this.buttons.push(
          this.panel.button('장착', () => void this.equip(item.itemCode), 'small primary', li),
        );
      } else if (a.equip === 'unequip') {
        this.buttons.push(this.panel.button('해제', () => void this.equip(null), 'small', li));
      } else if (a.use) {
        this.buttons.push(
          this.panel.button('쓰기', () => void this.use(item), 'small primary', li),
        );
      } else if (item.type === 'FOOD') {
        this.panel.add('span', { className: 'dim', textContent: '돌봄소에서 펫에게' }, li);
      }
      this.buttons.forEach((b) => (b.disabled = this.working));
    }
  }

  private async equip(itemCode: string | null): Promise<void> {
    await this.act(async () => {
      this.student = await students.equip(itemCode);
      this.message.show(itemCode ? '지팡이를 손에 쥐었다' : '지팡이를 내려놓았다', 'info');
    });
  }

  private async use(item: InventoryItem): Promise<void> {
    await this.act(async () => {
      const r = await inventory.use(item.itemCode);
      const healed = [
        r.hpHealed ? `HP +${r.hpHealed}` : '',
        r.mpRestored ? `MP +${r.mpRestored}` : '',
      ]
        .filter(Boolean)
        .join(' · ');
      // 남은 개수·HP·MP는 서버 응답으로 (다시 읽지 않아도 맞는다)
      this.items = this.items
        .map((i) => (i.itemCode === r.itemCode ? { ...i, quantity: r.left } : i))
        .filter((i) => i.quantity > 0);
      if (this.student) this.student = { ...this.student, hp: r.hp, mp: r.mp };
      this.message.show(`${item.name}을 마셨다! ${healed}`, 'info');
    });
  }

  /** 요청 하나 (버튼을 잠그고), 성공하면 HUD도 다시 읽는다 */
  private async act(work: () => Promise<void>): Promise<void> {
    if (this.working) return;
    this.working = true;
    this.message.clear();
    try {
      await busy(this.buttons, work);
      if (!this.open) return;
      this.hooks.changed();
    } catch (error) {
      if (!this.open) return;
      this.fail(error, '쓰지 못했어요');
    } finally {
      this.working = false;
      if (this.open) this.render();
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
