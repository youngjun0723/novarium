// 화면 위쪽의 내 정보 HUD (이름·별가루·기력) + 버튼. 학생 정보는 서버 값이 기준이다.
import Phaser from 'phaser';
import { ApiError, auth, students, type Student } from '../api';
import type { TitleData } from '../scenes/TitleScene';
import { Panel } from './overlay';

export class StatusHud {
  private readonly scene: Phaser.Scene;
  private readonly line: HTMLParagraphElement;
  private student: Student | null = null;
  private renderedAt = 0;
  private loading = false;
  /** 씬을 떠난 뒤 늦게 도착한 응답이 다른 씬 위에서 화면을 바꾸지 않게 */
  private alive = true;
  private readonly onLoaded: (student: Student) => void;

  constructor(scene: Phaser.Scene, onLoaded: (student: Student) => void) {
    this.scene = scene;
    this.onLoaded = onLoaded;
    scene.events.once(Phaser.Scenes.Events.SHUTDOWN, () => (this.alive = false));

    const info = new Panel(scene, 'hud');
    this.line = info.add('p', { textContent: '불러오는 중…' });

    const buttons = new Panel(scene, 'hud-buttons');
    const row = buttons.add('div', { className: 'row' });
    buttons.button('연습장', () => scene.scene.start('Practice'), 'small', row);
    buttons.button(
      '로그아웃',
      () => {
        auth.logout();
        scene.scene.start('Title');
      },
      'small',
      row,
    );
  }

  /** 씬 update에서 부른다. 1초마다 남은 시간을 다시 그리고, 회복 시각이 지나면 서버에 다시 묻는다 */
  update(time: number): void {
    // 첫 조회가 일시 오류로 실패했으면 3초마다 다시 시도한다 (성공해야 플레이어가 나타남)
    if (!this.student) {
      if (!this.loading && time - this.renderedAt > 3000) {
        this.renderedAt = time;
        void this.load();
      }
      return;
    }
    if (time - this.renderedAt < 1000) return;
    this.renderedAt = time;
    const next = this.student.nextEnergyAt;
    if (next && Date.parse(next) <= Date.now()) {
      void this.load();
    } else {
      this.render(this.student);
    }
  }

  async load(): Promise<void> {
    if (this.loading) return;
    this.loading = true;
    try {
      const student = await students.me();
      if (!this.alive) return;
      const first = this.student === null;
      this.student = student;
      this.render(student);
      if (first) this.onLoaded(student);
    } catch (error) {
      if (!this.alive) return;
      if (error instanceof ApiError && error.status === 401) {
        this.scene.scene.start('Title', { notice: '다시 로그인해 주세요' } satisfies TitleData);
      } else if (error instanceof ApiError && error.code === 'STUDENT_NOT_FOUND') {
        this.scene.scene.start('Avatar');
      } else {
        this.line.textContent = error instanceof ApiError ? error.message : '불러오지 못했습니다';
      }
    } finally {
      this.loading = false;
    }
  }

  private render(s: Student): void {
    const next = s.nextEnergyAt
      ? Math.max(0, Math.ceil((Date.parse(s.nextEnergyAt) - Date.now()) / 1000))
      : null;
    const regen =
      next === null ? '' : ` (+1 ${Math.floor(next / 60)}:${String(next % 60).padStart(2, '0')})`;
    this.line.textContent = `${s.name} Lv${s.level} · HP ${s.hp}/${s.stats.maxHp} · 별가루 ${s.stardust} · 기력 ${s.energy}/${s.maxEnergy}${regen}`;
  }
}
