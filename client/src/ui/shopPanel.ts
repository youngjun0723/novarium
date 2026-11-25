// 상점 패널 (docs/03 §7.2). 진열·가격·잔액은 서버 값 그대로 보여 주고, 구매도 서버가 판정한다
// (별가루 차감·가방 증가가 한 트랜잭션). 여기서는 수량만 1~99로 맞춰 보낸다.
import Phaser from 'phaser';
import { ApiError, inventory, shops, students, type ShopCode, type ShopItem } from '../api';
import type { TitleData } from '../scenes/TitleScene';
import { clampQuantity, itemEffectText, MAX_PURCHASE } from '../shop/view';
import { busy, Panel, type Message } from './overlay';

export interface ShopPanelHooks {
  /** 별가루·가방이 바뀌었다 (HUD 다시 읽기) */
  changed: () => void;
  closed: () => void;
}

export class ShopPanel {
  private readonly scene: Phaser.Scene;
  private readonly panel: Panel;
  private readonly hooks: ShopPanelHooks;
  private readonly shop: ShopCode;
  private readonly wallet: HTMLParagraphElement;
  private readonly list: HTMLUListElement;
  private readonly message: Message;
  private readonly owned = new Map<string, number>();
  private readonly ownedLabels = new Map<string, HTMLSpanElement>();
  private readonly buttons: HTMLButtonElement[] = [];

  constructor(scene: Phaser.Scene, shop: ShopCode, title: string, hooks: ShopPanelHooks) {
    this.scene = scene;
    this.shop = shop;
    this.hooks = hooks;
    this.panel = new Panel(scene, 'center shop');
    this.panel.add('p', { className: 'sub', textContent: title });
    this.wallet = this.panel.add('p', { className: 'dim', textContent: '불러오는 중…' });
    this.list = this.panel.add('ul');
    this.message = this.panel.message();
    this.panel.button('나가기', () => this.close(), 'small');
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

  async load(): Promise<void> {
    try {
      const [items, bag, me] = await Promise.all([
        shops.items(this.shop),
        inventory.list(),
        students.me(),
      ]);
      if (!this.open) return;
      for (const b of bag) this.owned.set(b.itemCode, b.quantity);
      this.showStardust(me.stardust);
      for (const item of items) this.row(item);
    } catch (error) {
      if (!this.open) return;
      this.fail(error, '상점을 열지 못했어요');
    }
  }

  private showStardust(stardust: number): void {
    this.wallet.textContent = `가진 별가루 ${stardust}`;
  }

  private row(item: ShopItem): void {
    const li = this.panel.add('li', {}, this.list);
    const head = this.panel.add('div', { className: 'row' }, li);
    this.panel.add('span', { textContent: `${item.name} · ${item.price}별가루` }, head);
    const ownedLabel = this.panel.add('span', { className: 'dim' }, head);
    this.ownedLabels.set(item.code, ownedLabel);
    this.renderOwned(item.code);

    const buy = this.panel.add('div', { className: 'row' }, li);
    this.panel.add('span', { className: 'dim', textContent: itemEffectText(item) }, buy);
    const qty = this.panel.add(
      'input',
      { type: 'number', min: '1', max: String(MAX_PURCHASE), value: '1', className: 'qty' },
      buy,
    );
    qty.setAttribute('aria-label', `${item.name} 수량`);
    const button = this.panel.button(
      '사기',
      () => void this.purchase(item, qty),
      'small primary',
      buy,
    );
    this.buttons.push(button);
  }

  private renderOwned(code: string): void {
    const label = this.ownedLabels.get(code);
    if (label) label.textContent = `가진 수 ${this.owned.get(code) ?? 0}`;
  }

  private async purchase(item: ShopItem, input: HTMLInputElement): Promise<void> {
    const quantity = clampQuantity(Number(input.value));
    input.value = String(quantity);
    this.message.clear();
    try {
      const r = await busy(this.buttons, () => shops.purchase(this.shop, item.code, quantity));
      if (!this.open) return;
      this.owned.set(r.itemCode, r.owned);
      this.renderOwned(r.itemCode);
      this.showStardust(r.stardust);
      this.message.show(`${item.name} ${r.quantity}개를 샀다!`, 'info');
      this.hooks.changed();
    } catch (error) {
      if (!this.open) return;
      this.fail(error, '사지 못했어요');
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
