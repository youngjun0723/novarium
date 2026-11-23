// 전투 화면 자리 (M4-5 임시판). 서버가 정한 적 구성만 보여 주고 들판으로 돌아간다.
// 게이지·행동 메뉴·이벤트 연출은 M4-6에서 이 씬에 만든다. 전투는 서버에 진행 중으로 남아 다시 닿으면 이어진다.
import Phaser from 'phaser';
import type { BattleResponse } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { monsterName } from '../data/monsters';
import { Panel } from '../ui/overlay';
import type { WorldData } from './WorldScene';

export interface BattleData {
  battle: BattleResponse;
  /** 끝나면 돌아갈 곳 (들판, 닿았던 자리) */
  back: WorldData;
}

export class BattleScene extends Phaser.Scene {
  private battleData!: BattleData;

  constructor() {
    super('Battle');
  }

  init(data: BattleData): void {
    this.battleData = data;
  }

  create(): void {
    const g = this.add.graphics();
    g.fillStyle(0x15132a).fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
    g.fillStyle(0x24203f).fillRect(0, 120, GAME_WIDTH, 2);

    const enemies = this.battleData.battle.units.filter((u) => u.side === 'ENEMY');
    const panel = new Panel(this, 'center');
    panel.add('h2', { textContent: '몬스터와 마주쳤다!' });
    panel.add('p', { textContent: enemies.map((u) => monsterName(u.code)).join(', ') });
    panel.add('p', { textContent: '(전투 화면은 다음 작업에서 만듭니다)', className: 'hint' });
    panel.button('들판으로', () => this.scene.start('World', this.battleData.back));
  }
}
