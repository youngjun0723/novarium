import Phaser from 'phaser';
import { ApiError, auth, students, type Student } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { drawAvatar } from '../ui/avatarArt';
import { Panel } from '../ui/overlay';
import type { TitleData } from './TitleScene';

const ELEMENT_NAME: Record<string, string> = {
  FIRE: '불',
  FROST: '서리',
  NATURE: '자연',
  STORM: '번개',
};

/** 본관 (임시). 맵·이동은 M3에서. 지금은 내 정보와 연습장 입구만 */
export class HubScene extends Phaser.Scene {
  private lines: HTMLParagraphElement[] = [];
  private avatar!: Phaser.GameObjects.Graphics;
  private student: Student | null = null;
  private renderedAt = 0;
  private loading = false;
  /** 씬을 떠난 뒤 늦게 도착한 응답이 다른 씬 위에서 화면을 바꾸지 않게 */
  private alive = false;

  constructor() {
    super('Hub');
  }

  create(): void {
    this.student = null;
    this.loading = false;
    this.alive = true;
    this.events.once(Phaser.Scenes.Events.SHUTDOWN, () => (this.alive = false));

    this.add.graphics().fillStyle(0x1b1832).fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);
    this.add.graphics().fillStyle(0x24203f).fillRect(40, 44, 56, 80);
    this.avatar = this.add.graphics();

    // 한글 정보는 HTML 레이어로 (캔버스 8px 한글은 뭉개진다)
    const info = new Panel(this, 'plain info');
    this.lines = ['sub', '', 'dim', '', ''].map((className) =>
      info.add('p', { className, textContent: '' }),
    );
    this.lines[0].textContent = '불러오는 중…';

    const panel = new Panel(this, 'bottom');
    const row = panel.add('div', { className: 'row' });
    panel.button('연습장', () => this.scene.start('Practice'), 'primary', row);
    panel.button(
      '로그아웃',
      () => {
        auth.logout();
        this.scene.start('Title');
      },
      '',
      row,
    );

    void this.loadStudent();
  }

  update(time: number): void {
    if (!this.student || time - this.renderedAt < 1000) return;
    this.renderedAt = time;
    // 다음 회복 시각이 지나면 서버에 다시 물어본다 (기력 값은 서버 계산이 기준)
    const next = this.student.nextEnergyAt;
    if (next && Date.parse(next) <= Date.now()) {
      void this.loadStudent();
    } else {
      this.renderInfo(this.student);
    }
  }

  private async loadStudent(): Promise<void> {
    if (this.loading) return;
    this.loading = true;
    try {
      const student = await students.me();
      if (!this.alive) return;
      this.student = student;
      this.avatar.clear();
      drawAvatar(this.avatar, 68, 116, student.appearance, student.mainElement, 2);
      this.renderInfo(student);
    } catch (error) {
      if (!this.alive) return;
      if (error instanceof ApiError && error.status === 401) {
        this.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
      } else if (error instanceof ApiError && error.code === 'STUDENT_NOT_FOUND') {
        this.scene.start('Avatar');
      } else {
        this.lines[0].textContent =
          error instanceof ApiError ? error.message : '불러오지 못했습니다';
      }
    } finally {
      this.loading = false;
    }
  }

  private renderInfo(s: Student): void {
    const next = s.nextEnergyAt
      ? Math.max(0, Math.ceil((Date.parse(s.nextEnergyAt) - Date.now()) / 1000))
      : null;
    const regen =
      next === null
        ? ''
        : ` (+1까지 ${Math.floor(next / 60)}:${String(next % 60).padStart(2, '0')})`;
    const texts = [
      `본관 · ${s.name}`,
      `${ELEMENT_NAME[s.mainElement] ?? s.mainElement} 원소 학생`,
      '맵은 준비 중 (M3)',
      `별가루 ${s.stardust}`,
      `기력 ${s.energy}/${s.maxEnergy}${regen}`,
    ];
    texts.forEach((text, i) => (this.lines[i].textContent = text));
  }
}
