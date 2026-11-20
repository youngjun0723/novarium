// 입력 폼처럼 캔버스로 그리기 번거로운 UI를 HTML로 캔버스 위에 띄운다.
// #ui 레이어를 캔버스와 같은 위치·크기로 맞추고, --px(정수 확대 배율)로 글자 크기를 맞춘다.
import Phaser from 'phaser';
import { ApiError } from '../api';

const layer = (): HTMLElement => {
  const el = document.getElementById('ui');
  if (!el) throw new Error('#ui 레이어가 없습니다 (index.html)');
  return el;
};

/** 캔버스 위치·확대 배율이 바뀔 때마다 #ui를 같은 자리, 같은 배율로 맞춘다 */
export function syncOverlay(game: Phaser.Game): void {
  const apply = () => {
    const rect = game.canvas.getBoundingClientRect();
    const ui = layer();
    ui.style.left = `${rect.left}px`;
    ui.style.top = `${rect.top}px`;
    ui.style.width = `${rect.width}px`;
    ui.style.height = `${rect.height}px`;
    ui.style.setProperty('--px', String(game.scale.zoom));
  };
  window.addEventListener('resize', () => requestAnimationFrame(apply));
  game.events.once(Phaser.Core.Events.READY, apply);
}

/** 씬에 붙는 HTML 패널. 씬이 끝나면 자동으로 사라진다. */
export class Panel {
  readonly root: HTMLDivElement;

  constructor(scene: Phaser.Scene, className = '') {
    this.root = document.createElement('div');
    this.root.className = `panel ${className}`.trim();
    layer().appendChild(this.root);
    scene.events.once(Phaser.Scenes.Events.SHUTDOWN, () => this.root.remove());
  }

  add<K extends keyof HTMLElementTagNameMap>(
    tag: K,
    props: Partial<HTMLElementTagNameMap[K]> = {},
    parent: HTMLElement = this.root,
  ): HTMLElementTagNameMap[K] {
    const el = Object.assign(document.createElement(tag), props);
    parent.appendChild(el);
    return el;
  }

  input(label: string, props: Partial<HTMLInputElement>): HTMLInputElement {
    const wrap = this.add('label', { className: 'field' });
    this.add('span', { textContent: label }, wrap);
    return this.add('input', props, wrap);
  }

  button(
    text: string,
    onClick: () => void,
    className = '',
    parent?: HTMLElement,
  ): HTMLButtonElement {
    const button = this.add('button', { type: 'button', textContent: text, className }, parent);
    button.addEventListener('click', onClick);
    return button;
  }

  /** 에러·안내 문구 자리 */
  message(): Message {
    return new Message(this.add('p', { className: 'message' }));
  }
}

export class Message {
  private readonly el: HTMLParagraphElement;

  constructor(el: HTMLParagraphElement) {
    this.el = el;
  }

  show(text: string, kind: 'error' | 'info' = 'error'): void {
    this.el.textContent = text;
    this.el.dataset.kind = kind;
  }

  clear(): void {
    this.el.textContent = '';
  }

  /** 서버 에러를 사람이 읽을 문구로 (필드별 사유가 있으면 함께) */
  showError(error: unknown): void {
    if (error instanceof ApiError) {
      const details = Object.values(error.details).filter(
        (v): v is string => typeof v === 'string',
      );
      this.show(details.length ? `${error.message}: ${details.join(', ')}` : error.message);
    } else {
      this.show('알 수 없는 오류가 발생했습니다');
    }
  }
}

/** 버튼을 잠근 채 비동기 작업을 하고 끝나면 푼다 (중복 제출 방지) */
export async function busy<T>(buttons: HTMLButtonElement[], work: () => Promise<T>): Promise<T> {
  buttons.forEach((b) => (b.disabled = true));
  try {
    return await work();
  } finally {
    buttons.forEach((b) => (b.disabled = false));
  }
}
