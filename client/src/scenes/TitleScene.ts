import Phaser from 'phaser';
import { auth } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { Panel } from '../ui/overlay';

export interface TitleData {
  /** 로그인이 풀렸을 때 등 이유를 보여 줄 문구 */
  notice?: string;
}

/** 타이틀. 클릭하거나 Enter를 누르면 로그인으로 */
export class TitleScene extends Phaser.Scene {
  constructor() {
    super('Title');
  }

  create(data: TitleData): void {
    const g = this.add.graphics();
    g.fillStyle(0x15132a).fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
    for (let i = 0; i < 40; i++) {
      const x = (i * 97) % GAME_WIDTH;
      const y = (i * 53) % 110;
      g.fillStyle(i % 3 ? 0x8a84b8 : 0xe8e4ff).fillRect(x, y, 1, 1);
    }
    this.add
      .text(GAME_WIDTH / 2, 60, 'NOVARIUM', {
        fontFamily: 'monospace',
        fontSize: '24px',
        color: '#e8e4ff',
      })
      .setOrigin(0.5)
      .setResolution(1);

    // 한글은 캔버스 8px로는 뭉개져서 HTML 레이어로 그린다
    const panel = new Panel(this, 'plain title-sub');
    panel.add('p', { className: 'sub', textContent: '노바리움 마법학교' });
    panel.add('p', { className: 'dim blink', textContent: '클릭 또는 Enter' });
    if (data.notice) panel.add('p', { className: 'message', textContent: data.notice });

    // 토큰이 남아 있으면(부팅 때 서버에 못 닿았던 경우) 로그인 대신 부팅 확인을 다시 한다
    const start = () => this.scene.start(auth.isLoggedIn() ? 'Boot' : 'Login');
    this.input.once(Phaser.Input.Events.POINTER_DOWN, start);
    this.input.keyboard?.once('keydown-ENTER', start);
  }
}
