import Phaser from 'phaser';
import { students, type Appearance, type Element } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { PALETTE_SIZE, drawAvatar } from '../ui/avatarArt';
import { Panel, busy } from '../ui/overlay';

/** 서버가 받아 주는 원소 (game-balance.yml selectable-elements와 같게) */
const ELEMENTS: readonly { value: Element; label: string }[] = [
  { value: 'FIRE', label: '불 (잿불 언덕)' },
  { value: 'FROST', label: '서리 (서리호수)' },
];

const PARTS: readonly { key: keyof Appearance; label: string }[] = [
  { key: 'skin', label: '피부' },
  { key: 'hair', label: '머리' },
  { key: 'outfit', label: '로브' },
];

/** 아바타 생성: 이름·주 원소·외형을 고르면 서버에 학생을 만든다 */
export class AvatarScene extends Phaser.Scene {
  private preview!: Phaser.GameObjects.Graphics;
  private appearance: Appearance = { skin: 0, hair: 0, outfit: 0 };
  private element: Element = 'FIRE';

  constructor() {
    super('Avatar');
  }

  create(): void {
    this.appearance = { skin: 0, hair: 0, outfit: 0 };
    this.element = 'FIRE';
    this.add.graphics().fillStyle(0x15132a).fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
    this.add
      .graphics()
      .fillStyle(0x24203f)
      .fillRect(24, 40, 96, 104)
      .lineStyle(1, 0x8a7cff)
      .strokeRect(24.5, 40.5, 95, 103);
    this.preview = this.add.graphics();
    this.redraw();

    const panel = new Panel(this, 'right');
    panel.add('h1', { textContent: '새 학생 등록' });
    const name = panel.input('이름 (한글·영문·숫자 2~12자)', { maxLength: 12 });

    const elementRow = panel.add('div', { className: 'row' });
    const elementButtons = ELEMENTS.map(({ value, label }) => {
      const button = panel.button(
        label,
        () => this.selectElement(value, elementButtons),
        'toggle',
        elementRow,
      );
      button.dataset.value = value;
      return button;
    });
    this.selectElement(this.element, elementButtons);

    for (const { key, label } of PARTS) {
      const row = panel.add('div', { className: 'row stepper' });
      panel.add('span', { textContent: label }, row);
      const value = panel.add('span', { className: 'value', textContent: '1' }, row);
      const step = (delta: number) => {
        this.appearance = {
          ...this.appearance,
          [key]: (this.appearance[key] + delta + PALETTE_SIZE) % PALETTE_SIZE,
        };
        value.textContent = String(this.appearance[key] + 1);
        this.redraw();
      };
      panel.button('◀', () => step(-1), 'small', row);
      panel.button('▶', () => step(1), 'small', row);
    }

    const message = panel.message();
    const create = panel.button('입학하기', () => void submit(), 'primary');

    const submit = async () => {
      message.clear();
      try {
        await busy([create], () => students.create(name.value, this.element, this.appearance));
        this.scene.start('World');
      } catch (error) {
        message.showError(error);
      }
    };
    name.focus();
  }

  private selectElement(value: Element, buttons: HTMLButtonElement[]): void {
    this.element = value;
    buttons.forEach((b) => b.classList.toggle('selected', b.dataset.value === value));
    this.redraw();
  }

  private redraw(): void {
    this.preview.clear();
    drawAvatar(this.preview, 72, 130, this.appearance, this.element, 3);
  }
}
