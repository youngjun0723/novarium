import Phaser from 'phaser';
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

/** 연습장: 배운 마법을 허수아비에게 써 보는 곳. 서버 통신·보상 없음 (docs/03-시스템설계.md §7) */
export class PracticeScene extends Phaser.Scene {
  private fx!: FxLayer;
  private stage!: PracticeStage;
  private buttons: Phaser.GameObjects.Text[] = [];

  constructor() {
    super('Practice');
  }

  create(): void {
    this.drawRoom();
    this.fx = new FxLayer(this, { width: GAME_WIDTH, height: GAME_HEIGHT });
    this.stage = new PracticeStage(this.fx, { casterX: CASTER_X, floorY: FLOOR_Y });
    this.createButtons();
    this.input.keyboard?.once('keydown-ESC', () => this.scene.start('World'));
  }

  update(_time: number, delta: number): void {
    this.fx.step(delta);
    this.stage.update(delta);
    this.fx.render();

    const [sx, sy] = this.fx.shake;
    this.cameras.main.setScroll(-sx, -sy);
    for (const b of this.buttons) b.setAlpha(this.stage.busy ? 0.4 : 1);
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
      .text(4, 4, 'PRACTICE ROOM  [1-6]  ESC: 본관', {
        fontFamily: 'monospace',
        fontSize: '8px',
        color: '#8a84b8',
      })
      .setResolution(1)
      .setScrollFactor(0);
  }

  private createButtons(): void {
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
        .on(Phaser.Input.Events.GAMEOBJECT_POINTER_DOWN, () => this.stage.cast(spell.code));
      this.buttons.push(button);
      this.input.keyboard?.on(`keydown-${['ONE', 'TWO', 'THREE', 'FOUR', 'FIVE', 'SIX'][i]}`, () =>
        this.stage.cast(spell.code),
      );
    });
  }
}
