import Phaser from 'phaser';
import { ApiError, magic } from '../api';
import { Panel } from '../ui/overlay';
import type { TitleData } from './TitleScene';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { FxLayer } from '../fx/FxLayer';
import { PracticeStage } from '../fx/practice';
import type { SpellCode } from '../fx/presets';

const SPELLS: readonly { code: SpellCode; label: string; color: string }[] = [
  { code: 'FIRE_1', label: 'FIRE 1', color: '#ffae35' },
  { code: 'FIRE_2', label: 'FIRE 2', color: '#ffae35' },
  { code: 'FIRE_3', label: 'FIRE 3', color: '#ffae35' },
  { code: 'FROST_1', label: 'FROST 1', color: '#a6ecff' },
  { code: 'FROST_2', label: 'FROST 2', color: '#a6ecff' },
  { code: 'FROST_3', label: 'FROST 3', color: '#a6ecff' },
];

const FLOOR_Y = 138;
const CASTER_X = 50;

/** 연습장: 배운 마법만 허수아비에게 써 보는 곳. 보상 없음, 서버 통신은 배운 마법 목록 조회뿐 (docs/03 §11) */
export class PracticeScene extends Phaser.Scene {
  private fx!: FxLayer;
  private stage!: PracticeStage;
  private buttons: Phaser.GameObjects.Text[] = [];
  /** 배운 마법 (서버 목록). 불러오기 전에는 비어 있어 아무것도 쓸 수 없다 */
  private learned = new Set<string>();
  /** 안내 한 줄 (한글은 캔버스가 아니라 HTML 오버레이로 — 8px 캔버스 한글은 뭉개짐) */
  private status!: HTMLParagraphElement;

  constructor() {
    super('Practice');
  }

  create(): void {
    this.drawRoom();
    this.fx = new FxLayer(this, { width: GAME_WIDTH, height: GAME_HEIGHT });
    this.stage = new PracticeStage(this.fx, { casterX: CASTER_X, floorY: FLOOR_Y });
    this.createButtons();
    this.status = new Panel(this, 'plain practice-note').add('p', {
      textContent: '배운 마법을 불러오는 중…',
    });
    this.learned = new Set();
    void this.loadLearned();
    this.input.keyboard?.once('keydown-ESC', () => this.scene.start('World'));
  }

  update(_time: number, delta: number): void {
    this.fx.step(delta);
    this.stage.update(delta);
    this.fx.render();

    const [sx, sy] = this.fx.shake;
    this.cameras.main.setScroll(-sx, -sy);
    SPELLS.forEach((spell, i) => {
      const usable = this.learned.has(spell.code) && !this.stage.busy;
      this.buttons[i]?.setAlpha(usable ? 1 : this.learned.has(spell.code) ? 0.4 : 0.15);
    });
  }

  /** 연습장은 배운 마법만 (docs/03 §11). 서버 통신은 이 목록 조회뿐이다 */
  private async loadLearned(): Promise<void> {
    try {
      const spells = await magic.spells();
      if (!this.sys.isActive()) return;
      this.learned = new Set(spells.filter((s) => s.learned).map((s) => s.code));
      this.status.textContent = '흐린 마법은 아직 배우지 않았다 (강의실에서 수업)';
    } catch (error) {
      if (!this.sys.isActive()) return;
      if (error instanceof ApiError && error.status === 401) {
        this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
        return;
      }
      this.status.textContent = '배운 마법을 불러오지 못했다. ESC로 나갔다 다시 와 주세요';
    }
  }

  private cast(code: SpellCode): void {
    if (this.learned.has(code)) this.stage.cast(code);
  }

  private drawRoom(): void {
    const g = this.add.graphics();
    g.fillStyle(0x15132a).fillRect(-8, -8, GAME_WIDTH + 16, FLOOR_Y + 8);
    g.fillStyle(0x24203f).fillRect(-8, FLOOR_Y, GAME_WIDTH + 16, 4);
    g.fillStyle(0x1b1832).fillRect(-8, FLOOR_Y + 4, GAME_WIDTH + 16, GAME_HEIGHT - FLOOR_Y + 4);
    g.lineStyle(1, 0x2e2950);
    for (let x = 0; x < GAME_WIDTH; x += 24)
      g.lineBetween(x + 0.5, FLOOR_Y + 4, x + 0.5, FLOOR_Y + 14);
    this.add
      .text(4, 4, 'PRACTICE ROOM  [1-6]  ESC: BACK', {
        fontFamily: 'monospace',
        fontSize: '8px',
        color: '#8a84b8',
      })
      .setResolution(1)
      .setScrollFactor(0);
  }

  private createButtons(): void {
    // Phaser는 씬 객체를 재사용하므로, 다시 들어오면 지난번(파괴된) 버튼을 비운다
    this.buttons = [];
    const width = Math.floor(GAME_WIDTH / SPELLS.length);
    SPELLS.forEach((spell, i) => {
      const button = this.add
        .text(i * width + width / 2, GAME_HEIGHT - 12, spell.label, {
          fontFamily: 'monospace',
          fontSize: '8px',
          color: spell.color,
          backgroundColor: '#0b0a14',
          padding: { x: 3, y: 2 },
        })
        .setOrigin(0.5)
        .setResolution(1)
        .setScrollFactor(0)
        .setDepth(2000)
        .setInteractive({ useHandCursor: true })
        .on(Phaser.Input.Events.GAMEOBJECT_POINTER_DOWN, () => this.cast(spell.code));
      this.buttons.push(button);
      this.input.keyboard?.on(`keydown-${['ONE', 'TWO', 'THREE', 'FOUR', 'FIVE', 'SIX'][i]}`, () =>
        this.cast(spell.code),
      );
    });
  }
}
