// 화면 아래 대화창. 한 줄씩 넘기고, 마지막 줄에서 넘기면 닫힌다.
import Phaser from 'phaser';
import { Panel } from './overlay';

export class DialogBox {
  private readonly panel: Panel;
  private readonly name: HTMLParagraphElement;
  private readonly text: HTMLParagraphElement;
  private lines: readonly string[] = [];
  private index = 0;
  private onClose: (() => void) | undefined;

  constructor(scene: Phaser.Scene) {
    this.panel = new Panel(scene, 'dialog');
    this.name = this.panel.add('p', { className: 'sub' });
    this.text = this.panel.add('p', { className: 'line' });
    this.panel.add('p', { className: 'dim hint', textContent: 'Space ▶' });
    this.panel.root.hidden = true;
  }

  get isOpen(): boolean {
    return !this.panel.root.hidden;
  }

  /** @param onClose 마지막 줄을 넘겨 닫힐 때 (예: 수호관의 강의실 안내) */
  open(speaker: string, lines: readonly string[], onClose?: () => void): void {
    if (lines.length === 0) return;
    this.onClose = onClose;
    this.lines = lines;
    this.index = 0;
    this.name.textContent = speaker;
    this.text.textContent = lines[0];
    this.panel.root.hidden = false;
  }

  /** 다음 줄로. 마지막이었으면 닫는다 */
  advance(): void {
    this.index++;
    if (this.index >= this.lines.length) {
      this.panel.root.hidden = true;
      const done = this.onClose;
      this.onClose = undefined;
      done?.();
      return;
    }
    this.text.textContent = this.lines[this.index];
  }
}
