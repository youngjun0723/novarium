// 강의실 (docs/03-시스템설계.md §4.2): 그 마을 원소 마법 수업. 룬을 한 획으로 따라 그리면 정확도를 계산해 서버에 낸다.
// 등급·진행도·습득은 서버가 정한다 (시간도 서버가 잰다). 정확도만 클라이언트 계산 — 문서화된 수용 위험.
import Phaser from 'phaser';
import { ApiError, magic, students, type Element, type LessonResult, type SpellInfo } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { spellName } from '../data/names';
import { RUNES } from '../data/runes';
import { BattleFx } from '../fx/battle';
import { FxLayer } from '../fx/FxLayer';
import { scoreStroke, type Pt } from '../lesson/rune';
import { Panel } from '../ui/overlay';
import type { TitleData } from './TitleScene';
import type { WorldData } from './WorldScene';

export interface LessonData {
  /** 이 강의실에서 가르치는 원소 (마을) */
  element: Element;
  teacher: string;
  back: WorldData;
}

/** 진행 중 수업 (시작 응답 또는 409의 details) */
interface OpenLesson {
  id: number;
  spellCode: string;
  expiresAt: string;
}

/** 룬 상자 (캔버스 좌표, 정사각형) */
// 오른쪽 HTML 패널(화면 44%부터)과 겹치지 않게 왼쪽에
const BOX = { x: 20, y: 32, size: 108 };
/** 서버가 3초 미만 제출을 거부하므로 여유를 두고 버튼을 연다 */
const SUBMIT_AFTER_MS = 3300;
/** 이어서 하는 수업의 남은 시간 상한 (서버 수업 시간 60초) */
const RESUME_MAX_MS = 60_000;
const COLORS: Record<Element, number> = {
  FIRE: 0xff8a2a,
  FROST: 0x62c8f4,
  NATURE: 0x7ac74a,
  STORM: 0xb07aff,
};
const REASONS = {
  YEAR: (s: SpellInfo) => `${s.reqYear}학년부터`,
  LEVEL: (s: SpellInfo) => `Lv${s.reqLevel}부터`,
  PREREQUISITE: (s: SpellInfo) => `${spellName(s.reqSpellCode ?? '')} 먼저`,
} as const;

export class LessonScene extends Phaser.Scene {
  private lessonData!: LessonData;
  private panel: Panel | null = null;
  private guide!: Phaser.GameObjects.Graphics;
  private ink!: Phaser.GameObjects.Graphics;
  private fxLayer!: FxLayer;
  private fx!: BattleFx;
  /** 그리는 중인 수업 (없으면 목록 화면) */
  private lesson: OpenLesson | null = null;
  private stroke: Pt[] = [];
  private drawing = false;
  private startedAt = 0;
  /** 제출 마감 (scene 시간 기준). 서버 시계와 기기 시계가 달라도 서버가 준 남은 시간만큼 센다 */
  private deadline = 0;
  private timerText: HTMLParagraphElement | null = null;
  /** 거절 사유 등 (타이머가 매 프레임 덮어쓰지 않는 줄) */
  private noteText: HTMLParagraphElement | null = null;
  private submitButton: HTMLButtonElement | null = null;
  private busy = false;
  /** 씬이 시작·종료될 때마다 오른다. 늦게 온 응답이 다른 화면을 건드리지 않게 */
  private generation = 0;

  constructor() {
    super('Lesson');
  }

  init(data: LessonData): void {
    this.lessonData = data;
    this.lesson = null;
    this.busy = false;
    // 지난 씬의 패널은 종료 때 DOM에서 빠졌다 → 새로 만든다
    this.panel = null;
    this.generation++;
  }

  create(): void {
    this.events.once(Phaser.Scenes.Events.SHUTDOWN, () => this.generation++);
    const g = this.add.graphics().setDepth(-10);
    g.fillStyle(0x15132a).fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
    // 칠판
    g.fillStyle(0x1f3a32).fillRect(BOX.x - 8, BOX.y - 8, BOX.size + 16, BOX.size + 16);
    g.lineStyle(2, 0x5a3a22).strokeRect(BOX.x - 9, BOX.y - 9, BOX.size + 18, BOX.size + 18);
    this.guide = this.add.graphics();
    this.ink = this.add.graphics();
    this.fxLayer = new FxLayer(this, { width: GAME_WIDTH, height: GAME_HEIGHT });
    this.fx = new BattleFx(this.fxLayer);
    this.bindPointer();
    void this.showList();
  }

  update(time: number, delta: number): void {
    this.fxLayer.step(delta);
    this.fx.update(delta);
    this.fxLayer.render();
    if (!this.lesson || this.busy) return;
    // 0초가 돼도 여기서 끝내지 않는다: 만료는 서버가 판정한다 (기기 시계가 틀려도 비용만 날리지 않게)
    const left = Math.max(0, Math.ceil((this.deadline - time) / 1000));
    if (this.timerText) {
      this.timerText.textContent = left > 0 ? `남은 시간 ${left}초` : '시간이 다 됐어요';
    }
    if (this.submitButton) {
      const wait = SUBMIT_AFTER_MS - (time - this.startedAt);
      this.submitButton.disabled = wait > 0 || this.stroke.length < 2;
      this.submitButton.textContent = wait > 0 ? `제출 (${Math.ceil(wait / 1000)})` : '제출';
    }
  }

  // ---------- 목록 ----------

  /** 패널 하나를 계속 쓴다 (새로 만들면 씬 종료 리스너가 쌓인다) */
  private replacePanel(className: string): Panel {
    if (!this.panel) this.panel = new Panel(this, className);
    this.panel.root.className = `panel ${className}`;
    this.panel.root.replaceChildren();
    return this.panel;
  }

  private async showList(message = ''): Promise<void> {
    const gen = this.generation;
    this.lesson = null;
    this.guide.clear();
    this.ink.clear();
    this.timerText = null;
    this.noteText = null;
    this.submitButton = null;
    const panel = this.replacePanel('right');
    panel.add('h1', { textContent: `${this.lessonData.teacher}의 강의실` });
    const note = panel.add('p', { className: 'message', textContent: message });
    // 응답을 기다리는 동안에도 나갈 수 있게 버튼을 먼저 둔다
    const list = panel.add('div');
    panel.button('돌아가기', () => this.scene.start('World', this.lessonData.back));
    try {
      const [spells, me] = await Promise.all([magic.spells(), students.me()]);
      if (gen !== this.generation) return;
      panel.add(
        'p',
        { className: 'dim', textContent: `학점 ${me.credits} · 기력 ${me.energy}/${me.maxEnergy}` },
        list,
      );
      for (const s of spells.filter((sp) => sp.element === this.lessonData.element)) {
        this.addSpellRow(panel, list, s);
      }
    } catch (error) {
      if (gen !== this.generation) return;
      if (this.handleAuth(error)) return;
      note.textContent = error instanceof ApiError ? error.message : '불러오지 못했습니다';
    }
  }

  private addSpellRow(panel: Panel, parent: HTMLElement, s: SpellInfo): void {
    const row = panel.add('div', { className: 'row' }, parent);
    const status = s.learned
      ? '익힘'
      : s.available
        ? `진행 ${s.progress}/${s.required}`
        : REASONS[s.unavailableReason ?? 'LEVEL'](s);
    panel.add('span', { textContent: `${spellName(s.code)} (${s.tier}단계) · ${status}` }, row);
    if (s.available) {
      panel.button(
        `수업 (학점 ${s.creditCost}·기력 ${s.energyCost})`,
        () => void this.start(s.code),
        'small primary',
        row,
      );
    }
  }

  private async start(spellCode: string): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    const gen = this.generation;
    try {
      const lesson = await magic.startLesson(spellCode);
      if (gen !== this.generation) return;
      // 남은 시간은 서버 값끼리 뺀다 (기기 시계와 비교하지 않음)
      this.beginDrawing(lesson, Date.parse(lesson.expiresAt) - Date.parse(lesson.startedAt));
    } catch (error) {
      if (gen !== this.generation) return;
      if (this.handleAuth(error)) return;
      // 새로고침 등으로 놓친 진행 중 수업이 있으면 그 수업을 이어서 한다
      const d = error instanceof ApiError ? error.details : {};
      if (
        error instanceof ApiError &&
        error.code === 'LESSON_IN_PROGRESS' &&
        typeof d.lessonId === 'number' &&
        typeof d.spellCode === 'string' &&
        typeof d.expiresAt === 'string'
      ) {
        // 시작 시각을 모르니 기기 시계로 어림한다 (틀려도 화면만 어긋나고 만료는 서버가 판정)
        const left = Math.min(RESUME_MAX_MS, Math.max(0, Date.parse(d.expiresAt) - Date.now()));
        this.beginDrawing(
          { id: d.lessonId, spellCode: d.spellCode, expiresAt: d.expiresAt },
          left,
          '이전에 시작한 수업을 이어서 합니다',
        );
        return;
      }
      void this.showList(error instanceof ApiError ? error.message : '수업을 시작하지 못했습니다');
    } finally {
      if (gen === this.generation) this.busy = false;
    }
  }

  // ---------- 그리기 ----------

  /** @param remainingMs 결과를 낼 수 있는 남은 시간 */
  private beginDrawing(lesson: OpenLesson, remainingMs: number, notice = ''): void {
    this.lesson = lesson;
    this.stroke = [];
    this.drawing = false;
    this.startedAt = this.time.now;
    this.deadline = this.time.now + remainingMs;
    this.drawGuide(lesson.spellCode);
    this.ink.clear();

    const panel = this.replacePanel('right');
    panel.add('h1', { textContent: spellName(lesson.spellCode) });
    panel.add('p', { textContent: '초록 점에서 시작해 룬을 한 획으로 따라 그리세요.' });
    panel.add('p', { className: 'dim', textContent: '정확하고 빠를수록(10초 이내) 높은 등급' });
    this.noteText = panel.add('p', { className: 'message', textContent: notice });
    this.timerText = panel.add('p', { className: 'sub' });
    const row = panel.add('div', { className: 'row' });
    panel.button('다시 그리기', () => this.clearStroke(), '', row);
    this.submitButton = panel.button('제출', () => void this.submit(), 'primary', row);
  }

  private drawGuide(spellCode: string): void {
    const rune = RUNES[spellCode] ?? [];
    // 이어서 하는 수업은 다른 원소일 수 있어 마법 코드에서 원소를 읽는다 (FIRE_1 → FIRE)
    const element = spellCode.split('_')[0] as Element;
    const color = COLORS[element] ?? COLORS[this.lessonData.element];
    const g = this.guide.clear();
    g.lineStyle(5, color, 0.25);
    this.polyline(g, rune);
    if (rune.length) {
      const start = this.toScreen(rune[0]);
      g.fillStyle(0x6ad36a).fillCircle(start.x, start.y, 3);
      const end = this.toScreen(rune[rune.length - 1]);
      g.lineStyle(1, 0xe8e4ff, 0.6).strokeCircle(end.x, end.y, 3);
    }
  }

  /** 0~1 상자 좌표의 점들을 캔버스에 선으로 잇는다 */
  private polyline(g: Phaser.GameObjects.Graphics, points: readonly Pt[]): void {
    if (points.length < 2) return;
    const first = this.toScreen(points[0]);
    g.beginPath();
    g.moveTo(first.x, first.y);
    for (const p of points.slice(1)) {
      const s = this.toScreen(p);
      g.lineTo(s.x, s.y);
    }
    g.strokePath();
  }

  private toScreen(p: Pt): Pt {
    return { x: BOX.x + p.x * BOX.size, y: BOX.y + p.y * BOX.size };
  }

  private toBox(x: number, y: number): Pt {
    return { x: (x - BOX.x) / BOX.size, y: (y - BOX.y) / BOX.size };
  }

  private bindPointer(): void {
    this.input.on(Phaser.Input.Events.POINTER_DOWN, (p: Phaser.Input.Pointer) => {
      if (!this.lesson || this.busy) return;
      // 한 획만 받는다: 다시 누르면 처음부터
      this.stroke = [this.toBox(p.worldX, p.worldY)];
      this.drawing = true;
      this.redrawInk();
    });
    this.input.on(Phaser.Input.Events.POINTER_MOVE, (p: Phaser.Input.Pointer) => {
      const last = this.stroke[this.stroke.length - 1];
      if (!this.drawing || !this.lesson || !last) return;
      const next = this.toBox(p.worldX, p.worldY);
      if (Math.hypot(next.x - last.x, next.y - last.y) < 0.008) return;
      this.stroke.push(next);
      this.redrawInk();
    });
    // 캔버스 밖(오른쪽 HTML 패널 위 등)에서 손을 떼도 획을 끝낸다
    const stop = () => (this.drawing = false);
    this.input.on(Phaser.Input.Events.POINTER_UP, stop);
    this.input.on(Phaser.Input.Events.POINTER_UP_OUTSIDE, stop);
    this.input.on(Phaser.Input.Events.GAME_OUT, stop);
  }

  private redrawInk(): void {
    const g = this.ink.clear();
    g.lineStyle(2, 0xfff3a6, 1);
    this.polyline(g, this.stroke);
  }

  private clearStroke(): void {
    this.stroke = [];
    this.drawing = false;
    this.ink.clear();
  }

  private async submit(): Promise<void> {
    const lesson = this.lesson;
    if (!lesson || this.busy) return;
    this.busy = true;
    const gen = this.generation;
    const accuracy = scoreStroke(this.stroke, RUNES[lesson.spellCode] ?? []);
    try {
      const result = await magic.submitLesson(lesson.id, Math.round(accuracy * 1000) / 1000);
      if (gen !== this.generation) return;
      this.showResult(lesson, result, accuracy);
    } catch (error) {
      if (gen !== this.generation) return;
      if (this.handleAuth(error)) return;
      if (error instanceof ApiError && error.code === 'LESSON_TOO_FAST') {
        // 아직 3초 전: 그대로 이어서 낼 수 있다
        if (this.noteText) this.noteText.textContent = error.message;
        return;
      }
      void this.showList(error instanceof ApiError ? error.message : '제출하지 못했습니다');
    } finally {
      if (gen === this.generation) this.busy = false;
    }
  }

  private showResult(lesson: OpenLesson, result: LessonResult, accuracy: number): void {
    this.lesson = null;
    this.timerText = null;
    this.submitButton = null;
    const panel = this.replacePanel('right');
    panel.add('h1', { textContent: `등급 ${result.grade}` });
    panel.add('p', { textContent: `정확도 ${Math.round(accuracy * 100)}%` });
    panel.add('p', {
      textContent: `${spellName(lesson.spellCode)} 진행 +${result.gained} → ${result.progress}/${result.required}`,
    });
    if (result.newlyLearned) {
      panel.add('p', { className: 'sub', textContent: '새 마법을 익혔다! 전투에서 쓸 수 있다' });
      this.fx.levelUp({ x: BOX.x + BOX.size / 2, y: BOX.y + BOX.size });
    }
    panel.button('목록으로', () => void this.showList(), 'primary');
  }

  /** 401이면 타이틀로. 처리했으면 true */
  private handleAuth(error: unknown): boolean {
    if (error instanceof ApiError && error.status === 401) {
      this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
      return true;
    }
    return false;
  }
}
