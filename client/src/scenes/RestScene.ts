// 온실 쉼터 (docs/02 §2, docs/03 §10): 벤치에 앉아 30초 쉬면 HP·MP가 가득 찬다 (기력 10, 하루 5번).
// 30초는 화면 연출이고, 다 쉬었을 때 요청 한 번으로 서버가 회복한다 (2026-11-24 결정). 횟수·기력·가득 판정은 서버.
import Phaser from 'phaser';
import { ApiError, battles, greenhouse, students, type RestInfo, type Student } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { FxLayer } from '../fx/FxLayer';
import { GreenhouseFx } from '../fx/greenhouse';
import { PLAYER_HEIGHT, playerTexture } from '../gfx/playerTexture';
import { REST_BLOCK_TEXT, REST_MS, restBlocked, restProgress } from '../shop/view';
import { Panel, type Message } from '../ui/overlay';
import type { TitleData } from './TitleScene';
import type { WorldData } from './WorldScene';

export interface RestData {
  back: WorldData;
}

const REST_LABEL = `쉬기 (${REST_MS / 1000}초)`;

/** 서버에 진행 중 전투가 있는가 (없으면 404) */
async function hasOngoingBattle(): Promise<boolean> {
  try {
    await battles.current();
    return true;
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) return false;
    throw error;
  }
}

const FOUNTAIN = { x: 236, y: 104 } as const;
// 아래쪽 HTML 패널에 가리지 않게 벤치는 위쪽에
const BENCH = { x: 96, y: 100 } as const;

export class RestScene extends Phaser.Scene {
  private restData!: RestData;
  private fxLayer!: FxLayer;
  private fx!: GreenhouseFx;
  private student: Student | null = null;
  private info: RestInfo | null = null;
  /** 쉬기 시작한 scene 시각 (쉬지 않으면 null) */
  private restingSince: number | null = null;
  private sending = false;
  private generation = 0;
  private status!: HTMLParagraphElement;
  private left!: HTMLParagraphElement;
  private bar!: HTMLDivElement;
  private fill!: HTMLDivElement;
  private message!: Message;
  private restButton!: HTMLButtonElement;

  constructor() {
    super('Rest');
  }

  init(data: RestData): void {
    this.restData = data;
    this.student = null;
    this.info = null;
    this.restingSince = null;
    this.sending = false;
    this.generation++;
  }

  create(): void {
    this.events.once(Phaser.Scenes.Events.SHUTDOWN, () => this.generation++);
    this.drawGreenhouse();
    this.fxLayer = new FxLayer(this, { width: GAME_WIDTH, height: GAME_HEIGHT });
    this.fx = new GreenhouseFx(this.fxLayer);
    this.fx.fountain(FOUNTAIN);
    this.buildPanel();
    this.input.keyboard?.once('keydown-ESC', () => this.leave());
    void this.loadState();
  }

  update(time: number, delta: number): void {
    this.fxLayer.step(delta);
    this.fxLayer.render();
    if (this.restingSince === null) return;
    const elapsed = time - this.restingSince;
    const p = restProgress(elapsed);
    this.fill.style.width = `${Math.round(p * 100)}%`;
    if (p < 1) {
      this.restButton.textContent = `일어나기 (${Math.ceil((REST_MS - elapsed) / 1000)}초)`;
      return;
    }
    this.restingSince = null;
    void this.finish();
  }

  // ---------- 그리기 ----------

  /** 유리 온실 (코드로 그린 오리지널 배경): 유리 벽·화분·벤치. 분수는 pixelfx */
  private drawGreenhouse(): void {
    const g = this.add.graphics().setDepth(-10);
    // 유리 벽 (위쪽)
    g.fillStyle(0x24463e).fillRect(0, 0, GAME_WIDTH, 96);
    for (let x = 0; x < GAME_WIDTH; x += 32) {
      g.fillStyle(0x3e7a66).fillRect(x + 2, 6, 28, 84);
      g.fillStyle(0x5aa88a).fillRect(x + 4, 8, 6, 80);
      g.fillStyle(0x1c362f).fillRect(x, 0, 2, 96);
    }
    g.fillStyle(0x1c362f).fillRect(0, 46, GAME_WIDTH, 2);
    // 바닥 타일
    for (let y = 96; y < GAME_HEIGHT; y += 8) {
      for (let x = 0; x < GAME_WIDTH; x += 8) {
        g.fillStyle((x + y) % 16 === 0 ? 0x7a6a52 : 0x6e5f4a).fillRect(x, y, 8, 8);
      }
    }
    // 화분
    for (const x of [16, 152, 300]) {
      g.fillStyle(0xa8582e).fillRect(x - 7, 84, 14, 12);
      g.fillStyle(0x3e8a4a).fillCircle(x, 76, 10);
      g.fillStyle(0x5aa864).fillCircle(x - 3, 72, 5);
    }
    // 벤치
    g.fillStyle(0x6a4a2a).fillRect(BENCH.x - 26, BENCH.y - 10, 52, 4);
    g.fillStyle(0x8a6a3a).fillRect(BENCH.x - 26, BENCH.y - 4, 52, 4);
    g.fillStyle(0x4a3420)
      .fillRect(BENCH.x - 22, BENCH.y, 3, 8)
      .fillRect(BENCH.x + 19, BENCH.y, 3, 8);
  }

  private drawStudent(s: Student): void {
    this.add
      .image(BENCH.x, BENCH.y, playerTexture(this, s.appearance, s.mainElement))
      .setDisplayOrigin(8, PLAYER_HEIGHT - 4);
  }

  // ---------- 패널 ----------

  private buildPanel(): void {
    const panel = new Panel(this, 'rest');
    panel.add('p', { className: 'sub', textContent: '온실 쉼터' });
    this.status = panel.add('p', { textContent: '불러오는 중…' });
    this.left = panel.add('p', { className: 'dim' });
    this.bar = panel.add('div', { className: 'progress', hidden: true });
    this.fill = panel.add('div', {}, this.bar);
    this.message = panel.message();
    const row = panel.add('div', { className: 'row' });
    this.restButton = panel.button(REST_LABEL, () => this.toggleRest(), 'primary', row);
    this.restButton.disabled = true;
    panel.button('나가기 (ESC)', () => this.leave(), '', row);
  }

  private render(): void {
    const s = this.student;
    const info = this.info;
    if (!s || !info) return;
    this.status.textContent = `HP ${s.hp}/${s.stats.maxHp} · MP ${s.mp}/${s.stats.maxMp} · 기력 ${s.energy}/${s.maxEnergy}`;
    this.left.textContent = `오늘 남은 휴식 ${info.restsLeft}번 · 기력 ${info.energyCost} → HP·MP 가득`;
    const resting = this.restingSince !== null;
    this.bar.hidden = !resting && !this.sending;
    if (!resting) this.restButton.textContent = REST_LABEL;
    this.restButton.disabled = this.sending;
  }

  // ---------- 데이터 ----------

  private async loadState(): Promise<void> {
    const gen = this.generation;
    try {
      const [s, info] = await Promise.all([students.me(), greenhouse.info()]);
      if (gen !== this.generation) return;
      const first = this.student === null;
      this.student = s;
      this.info = info;
      if (first) this.drawStudent(s);
      this.render();
    } catch (error) {
      if (gen !== this.generation) return;
      this.fail(error, '쉼터 정보를 읽지 못했어요');
    }
  }

  /**
   * 쉬기 ↔ 일어나기. 서버가 거절할 게 뻔하면 30초를 기다리게 하지 않는다 —
   * 누른 순간 학생·남은 횟수·진행 중 전투를 서버에서 다시 읽어 판단한다 (기력은 시간이 지나면 오르므로)
   */
  private toggleRest(): void {
    if (this.sending) return;
    if (this.restingSince !== null) {
      this.restingSince = null;
      this.fx.stopRest();
      this.message.show('쉬다가 일어났다 (기력은 그대로)', 'info');
      this.render();
      return;
    }
    void this.startRest();
  }

  private async startRest(): Promise<void> {
    const gen = this.generation;
    this.sending = true;
    this.render();
    try {
      const [s, info, battleOngoing] = await Promise.all([
        students.me(),
        greenhouse.info(),
        hasOngoingBattle(),
      ]);
      if (gen !== this.generation) return;
      this.student = s;
      this.info = info;
      const block = restBlocked(s, info, battleOngoing);
      if (block) {
        this.message.show(REST_BLOCK_TEXT[block]);
        return;
      }
      this.message.show('벤치에 앉아 분수 소리를 듣는다…', 'info');
      this.restingSince = this.time.now;
      this.fill.style.width = '0%';
      this.fx.startRest({ x: BENCH.x, y: BENCH.y + 4 });
    } catch (error) {
      if (gen !== this.generation) return;
      this.fail(error, '쉼터 정보를 읽지 못했어요');
    } finally {
      if (gen === this.generation) {
        this.sending = false;
        this.render();
      }
    }
  }

  /** 30초가 지났다: 서버에 쉬었다고 알리고 결과(HP·MP·기력·남은 횟수)로 맞춘다 */
  private async finish(): Promise<void> {
    const gen = this.generation;
    this.sending = true;
    this.render();
    try {
      const r = await greenhouse.rest();
      if (gen !== this.generation) return;
      if (this.student) this.student = { ...this.student, hp: r.hp, mp: r.mp, energy: r.energy };
      if (this.info) this.info = { ...this.info, restsLeft: r.restsLeft };
      this.fx.healed({ x: BENCH.x, y: BENCH.y + 4 });
      this.message.show('몸이 가벼워졌다! HP·MP가 가득 찼다', 'info');
    } catch (error) {
      if (gen !== this.generation) return;
      this.fx.stopRest();
      this.fail(error, '쉬지 못했어요');
      // 거절 사유(오늘 횟수·기력 등)가 바뀌었을 수 있으니 서버 값을 다시 읽는다
      void this.loadState();
    } finally {
      if (gen === this.generation) {
        this.sending = false;
        this.render();
      }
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

  /** 쉬는 도중에 나가면 요청은 보내지 않는다 (기력도 그대로) */
  private leave(): void {
    this.scene.start('World', this.restData.back);
  }
}
