// 기숙사 내 방 (docs/03 §8, M7-5b). 놓기·회전·빼기는 화면에서 하고, 저장할 때 서버가 범위·겹침·보유를 다시 판정한다.
// 서버가 준 version을 들고 있다가 저장할 때 돌려보낸다 — 다른 탭에서 먼저 저장했으면 409, 그때는 최신 방을 다시 불러온다.
import Phaser from 'phaser';
import { ApiError, dorm, type DormRoom } from '../api';
import {
  checkPlace,
  footprint,
  layoutChanged,
  nextRotation,
  PLACE_TEXT,
  placedAt,
  remaining,
  sizesOf,
  toRotation,
  type Rotation,
  type Sizes,
  type Spot,
} from '../dorm/layout';
import { furnitureTexture } from '../gfx/furnitureTexture';
import { Panel, type Message } from '../ui/overlay';
import type { TitleData } from './TitleScene';
import type { WorldData } from './WorldScene';

export interface DormData {
  back: WorldData;
}

const CELL = 16;
// 오른쪽 HTML 패널에 가리지 않게 방은 왼쪽에
const ROOM_X = 16;
const ROOM_Y = 44;

interface Held {
  itemCode: string;
  rotation: Rotation;
}

export class DormScene extends Phaser.Scene {
  private dormData!: DormData;
  private room: DormRoom | null = null;
  private sizes: Sizes = {};
  /** 서버에 저장된 배치 */
  private saved: Spot[] = [];
  /** 화면에서 고치는 중인 배치 */
  private layout: Spot[] = [];
  /** 손에 든 가구 (놓을 자리를 고르는 중) */
  private held: Held | null = null;
  private hover: { x: number; y: number } | null = null;
  private sending = false;
  /** 저장하지 않고 나가려면 한 번 더 */
  private leaveArmed = false;
  private generation = 0;
  private roomGraphics!: Phaser.GameObjects.Graphics;
  private pieces!: Phaser.GameObjects.Container;
  private ghost!: Phaser.GameObjects.Image;
  private status!: HTMLParagraphElement;
  private list!: HTMLUListElement;
  private message!: Message;
  private controls: HTMLButtonElement[] = [];
  private saveButton!: HTMLButtonElement;
  private panel!: Panel;

  constructor() {
    super('Dorm');
  }

  init(data: DormData): void {
    this.dormData = data;
    this.room = null;
    this.sizes = {};
    this.saved = [];
    this.layout = [];
    this.held = null;
    this.hover = null;
    this.sending = false;
    this.leaveArmed = false;
    this.controls = [];
    this.generation++;
  }

  create(): void {
    this.events.once(Phaser.Scenes.Events.SHUTDOWN, () => this.generation++);
    this.drawWalls();
    this.roomGraphics = this.add.graphics().setDepth(-5);
    this.pieces = this.add.container(0, 0);
    this.ghost = this.add.image(0, 0, '__WHITE').setVisible(false).setAlpha(0.7).setDepth(10);
    this.buildPanel();
    this.input.on('pointermove', (p: Phaser.Input.Pointer) => this.onMove(p));
    this.input.on('pointerdown', (p: Phaser.Input.Pointer) => this.onClick(p));
    const kb = this.input.keyboard;
    kb?.on('keydown-R', () => this.rotate());
    kb?.on('keydown-ESC', () => (this.held ? this.drop() : this.leave()));
    void this.loadRoom();
  }

  // ---------- 그리기 ----------

  /** 방 위쪽 벽과 창문 (코드로 그린 오리지널 배경) */
  private drawWalls(): void {
    const g = this.add.graphics().setDepth(-10);
    g.fillStyle(0x1d1a30).fillRect(0, 0, 400, 400);
    g.fillStyle(0x3a2e4a).fillRect(ROOM_X - 4, ROOM_Y - 30, 168, 30);
    g.fillStyle(0x4a3c5c).fillRect(ROOM_X - 4, ROOM_Y - 30, 168, 2);
    g.fillStyle(0x24203f).fillRect(ROOM_X + 60, ROOM_Y - 24, 40, 18);
    g.fillStyle(0x62c8f4).fillRect(ROOM_X + 62, ROOM_Y - 22, 36, 14);
    g.fillStyle(0xdcfbff).fillRect(ROOM_X + 64, ROOM_Y - 20, 3, 3);
    g.fillStyle(0x24203f).fillRect(ROOM_X + 79, ROOM_Y - 22, 2, 14);
  }

  /** 나무 바닥과 칸 줄 (방 크기는 서버 값) */
  private drawRoom(width: number, height: number): void {
    const g = this.roomGraphics.clear();
    g.fillStyle(0x5a3e2a).fillRect(ROOM_X - 4, ROOM_Y - 2, width * CELL + 8, height * CELL + 6);
    for (let y = 0; y < height; y++) {
      for (let x = 0; x < width; x++) {
        g.fillStyle((x + y) % 2 === 0 ? 0x8a6242 : 0x825a3c);
        g.fillRect(ROOM_X + x * CELL, ROOM_Y + y * CELL, CELL, CELL);
        g.fillStyle(0x6a4a30).fillRect(ROOM_X + x * CELL, ROOM_Y + y * CELL + CELL - 1, CELL, 1);
      }
    }
  }

  /** 가구 그림의 가운데 좌표 (회전해도 차지한 칸들의 가운데) */
  private centerOf(spot: Spot): { x: number; y: number } {
    const f = footprint(this.sizes[spot.itemCode], spot.rotation);
    return {
      x: ROOM_X + (spot.x + f.width / 2) * CELL,
      y: ROOM_Y + (spot.y + f.height / 2) * CELL,
    };
  }

  private texture(code: string): string {
    const size = this.sizes[code];
    return furnitureTexture(this, code, size.width, size.height);
  }

  private renderPieces(): void {
    this.pieces.removeAll(true);
    for (const spot of this.layout) {
      const c = this.centerOf(spot);
      this.pieces.add(
        this.add.image(c.x, c.y, this.texture(spot.itemCode)).setAngle(spot.rotation),
      );
    }
  }

  private renderGhost(): void {
    const held = this.held;
    const room = this.room;
    if (!held || !room || !this.hover) {
      this.ghost.setVisible(false);
      return;
    }
    const spot: Spot = { ...held, ...this.hover };
    const ok = checkPlace(room, this.layout, spot, this.sizes, this.left(held.itemCode)) === 'OK';
    const c = this.centerOf(spot);
    this.ghost
      .setTexture(this.texture(held.itemCode))
      .setPosition(c.x, c.y)
      .setAngle(held.rotation)
      .setTint(ok ? 0x9cff9c : 0xff8a8a)
      .setVisible(true);
  }

  // ---------- 패널 ----------

  private buildPanel(): void {
    this.panel = new Panel(this, 'dorm');
    this.panel.add('p', { className: 'sub', textContent: '내 방' });
    this.status = this.panel.add('p', { textContent: '불러오는 중…' });
    this.panel.add('p', {
      className: 'dim',
      textContent: '들기 → 칸을 눌러 놓기 · 놓인 가구를 누르면 다시 들기 · R 회전 · ESC 내려놓기',
    });
    this.list = this.panel.add('ul');
    this.message = this.panel.message();
    const row = this.panel.add('div', { className: 'row' });
    this.controls.push(this.panel.button('회전 (R)', () => this.rotate(), 'small', row));
    this.saveButton = this.panel.button('저장', () => void this.save(), 'small primary', row);
    this.controls.push(this.saveButton);
    this.controls.push(this.panel.button('되돌리기', () => this.revert(), 'small', row));
    this.controls.push(this.panel.button('나가기', () => this.leave(), 'small', row));
  }

  private left(code: string): number {
    return remaining(this.room?.furniture ?? [], this.layout).get(code) ?? 0;
  }

  private get dirty(): boolean {
    return layoutChanged(this.saved, this.layout);
  }

  private render(): void {
    this.renderPieces();
    this.renderGhost();
    const room = this.room;
    if (!room) return;
    const changed = this.dirty;
    this.status.textContent =
      `가구 ${this.layout.length}개 놓음` + (changed ? ' · 저장하지 않은 변경 있음' : '');
    this.list.replaceChildren();
    if (room.furniture.length === 0) {
      this.panel.add(
        'li',
        {
          className: 'dim',
          textContent: '가진 가구가 없어요. 로살린 가구점에서 사 오세요',
        },
        this.list,
      );
    }
    for (const f of room.furniture) {
      const li = this.panel.add('li', { className: 'row' }, this.list);
      if (this.held?.itemCode === f.itemCode) li.classList.add('held');
      const left = this.left(f.itemCode);
      this.panel.add('span', { textContent: `${f.name} ${f.width}×${f.height}` }, li);
      this.panel.add('span', { className: 'dim', textContent: `남은 ${left}` }, li);
      const take = this.panel.button('들기', () => this.take(f.itemCode), 'small', li);
      take.disabled = this.sending || left <= 0;
    }
    for (const b of this.controls) b.disabled = this.sending;
    this.saveButton.disabled = this.sending || !changed;
  }

  // ---------- 편집 ----------

  private cellAt(p: Phaser.Input.Pointer): { x: number; y: number } | null {
    const room = this.room;
    if (!room) return null;
    const x = Math.floor((p.worldX - ROOM_X) / CELL);
    const y = Math.floor((p.worldY - ROOM_Y) / CELL);
    if (x < 0 || y < 0 || x >= room.width || y >= room.height) return null;
    return { x, y };
  }

  private onMove(p: Phaser.Input.Pointer): void {
    this.hover = this.cellAt(p);
    this.renderGhost();
  }

  private onClick(p: Phaser.Input.Pointer): void {
    if (this.sending || !this.room) return;
    const cell = this.cellAt(p);
    if (!cell) return;
    this.leaveArmed = false;
    if (this.held) this.place(cell);
    else this.pickUp(cell);
  }

  private take(code: string): void {
    if (this.sending || this.left(code) <= 0) return;
    this.held = { itemCode: code, rotation: 0 };
    this.message.clear();
    this.render();
  }

  private place(cell: { x: number; y: number }): void {
    const held = this.held;
    const room = this.room;
    if (!held || !room) return;
    const spot: Spot = { ...held, ...cell };
    const result = checkPlace(room, this.layout, spot, this.sizes, this.left(held.itemCode));
    if (result !== 'OK') {
      this.message.show(PLACE_TEXT[result]);
      return;
    }
    this.layout = [...this.layout, spot];
    this.held = null;
    this.message.clear();
    this.render();
  }

  /** 놓인 가구를 다시 든다 (배치에서 빠지고, 놓지 않으면 가방으로) */
  private pickUp(cell: { x: number; y: number }): void {
    const index = placedAt(this.layout, this.sizes, cell.x, cell.y);
    if (index < 0) return;
    const spot = this.layout[index];
    this.layout = this.layout.filter((_, i) => i !== index);
    this.held = { itemCode: spot.itemCode, rotation: spot.rotation };
    this.message.clear();
    this.render();
  }

  private rotate(): void {
    if (!this.held) return;
    this.held = { ...this.held, rotation: nextRotation(this.held.rotation) };
    this.renderGhost();
  }

  /** 들고 있던 가구를 내려놓지 않고 가방으로 */
  private drop(): void {
    this.held = null;
    this.render();
  }

  private revert(): void {
    if (this.sending) return;
    this.layout = [...this.saved];
    this.held = null;
    this.leaveArmed = false;
    this.message.clear();
    this.render();
  }

  // ---------- 서버 ----------

  private apply(room: DormRoom): void {
    this.room = room;
    this.sizes = sizesOf(room);
    this.saved = room.placements.map((p) => ({
      itemCode: p.itemCode,
      x: p.x,
      y: p.y,
      rotation: toRotation(p.rotation),
    }));
    this.layout = [...this.saved];
    this.held = null;
    this.leaveArmed = false;
    this.drawRoom(room.width, room.height);
    this.render();
  }

  /** 서버의 방으로 다시 그린다. 불러왔으면 true (실패해도 버튼을 다시 쓸 수 있게 render) */
  private async loadRoom(): Promise<boolean> {
    const gen = this.generation;
    try {
      const room = await dorm.room();
      if (gen !== this.generation) return false;
      this.apply(room);
      return true;
    } catch (error) {
      if (gen !== this.generation) return false;
      this.fail(error, '방을 불러오지 못했어요');
      this.render();
      return false;
    }
  }

  private async save(): Promise<void> {
    const room = this.room;
    if (!room || this.sending) return;
    // 든 가구는 배치에서 빠져 있다: 그대로 저장하면 방에서 사라지므로 먼저 놓거나 ESC로 내려놓게 한다 (리뷰 반영)
    if (this.held) {
      this.message.show('들고 있는 가구를 먼저 놓거나 ESC로 내려놓아 주세요');
      return;
    }
    if (!this.dirty) return;
    const gen = this.generation;
    this.sending = true;
    this.held = null;
    this.message.clear();
    this.render();
    try {
      const saved = await dorm.save(room.version, this.layout);
      if (gen !== this.generation) return;
      this.sending = false;
      this.apply(saved);
      this.message.show('방을 저장했다!', 'info');
    } catch (error) {
      if (gen !== this.generation) return;
      this.sending = false;
      if (error instanceof ApiError && error.status === 409) {
        // 다른 탭·기기에서 먼저 저장했다: 덮어쓰지 않고 최신 방을 보여 준다
        // 다시 불러오기에 실패하면 그 에러가 보이도록 '불러왔다'는 성공했을 때만 (리뷰 반영)
        if (await this.loadRoom()) {
          this.message.show('다른 곳에서 먼저 저장했어요. 최신 방을 다시 불러왔어요');
        }
        return;
      }
      this.fail(error, '저장하지 못했어요');
      this.render();
    }
  }

  private fail(error: unknown, fallback: string): void {
    if (error instanceof ApiError && error.status === 401) {
      this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
      return;
    }
    if (error instanceof ApiError) this.message.showError(error);
    else this.message.show(fallback);
  }

  private leave(): void {
    if (this.sending) return;
    if (this.dirty && !this.leaveArmed) {
      this.leaveArmed = true;
      this.message.show('저장하지 않은 변경이 있어요. 한 번 더 누르면 그대로 나가요');
      return;
    }
    this.scene.start('World', this.dormData.back);
  }
}
