// 화면 위쪽의 내 정보 HUD (이름·별가루·기력) + 버튼. 학생 정보는 서버 값이 기준이다.
import Phaser from 'phaser';
import { ApiError, auth, missions, students, type Student } from '../api';
import { missionText } from '../data/missions';
import { rewardText, STATUS_LABEL } from '../mission/offer';
import type { TitleData } from '../scenes/TitleScene';
import { BagPanel } from './bagPanel';
import { Panel } from './overlay';

export class StatusHud {
  private readonly scene: Phaser.Scene;
  private readonly line: HTMLParagraphElement;
  private student: Student | null = null;
  private renderedAt = 0;
  private loading = false;
  /** 씬을 떠난 뒤 늦게 도착한 응답이 다른 씬 위에서 화면을 바꾸지 않게 */
  private alive = true;
  private missionPanel: Panel | null = null;
  private bagPanel: BagPanel | null = null;
  /** 미션·가방·연습장 버튼 (상점·선택 패널이 열린 동안 잠근다 — 패널이 겹치지 않게) */
  private readonly lockable: HTMLButtonElement[] = [];
  private reloadAfter = false;
  private readonly onLoaded: (student: Student) => void;

  constructor(scene: Phaser.Scene, onLoaded: (student: Student) => void) {
    this.scene = scene;
    this.onLoaded = onLoaded;
    scene.events.once(Phaser.Scenes.Events.SHUTDOWN, () => (this.alive = false));

    const info = new Panel(scene, 'hud');
    this.line = info.add('p', { textContent: '불러오는 중…' });

    const buttons = new Panel(scene, 'hud-buttons');
    const row = buttons.add('div', { className: 'row' });
    this.lockable.push(
      buttons.button('미션', () => void this.toggleMissions(), 'small', row),
      buttons.button('가방', () => this.toggleBag(), 'small', row),
      buttons.button('연습장', () => scene.scene.start('Practice'), 'small', row),
    );
    buttons.button(
      '로그아웃',
      () => {
        // 토큰은 즉시 지워지고 서버 폐기 요청은 뒤에서 끝난다 — 기다리지 않고 바로 타이틀로
        void auth.logout();
        scene.scene.start('Title');
      },
      'small',
      row,
    );
  }

  /** 가방 (지팡이 장착·물약). 다시 누르면 닫는다. 미션 목록과 겹치지 않게 하나만 연다 */
  private toggleBag(): void {
    if (this.bagPanel?.open) {
      this.bagPanel.close();
      return;
    }
    this.closeMissions();
    const bag = new BagPanel(this.scene, {
      changed: () => void this.load(),
      closed: () => {
        if (this.bagPanel === bag) this.bagPanel = null;
      },
    });
    this.bagPanel = bag;
    void bag.load();
  }

  /** 메인 미션 목록 (서버 상태 그대로). 다시 누르면 닫는다 */
  private async toggleMissions(): Promise<void> {
    this.bagPanel?.close();
    if (this.missionPanel) {
      this.missionPanel.root.remove();
      this.missionPanel = null;
      return;
    }
    const panel = new Panel(this.scene, 'center mission-list');
    this.missionPanel = panel;
    panel.add('p', { className: 'sub', textContent: '메인 미션' });
    const list = panel.add('ul');
    const message = panel.message();
    panel.button(
      '닫기',
      () => {
        panel.root.remove();
        if (this.missionPanel === panel) this.missionPanel = null;
      },
      'small',
    );
    try {
      const all = await missions.list();
      if (!this.alive || this.missionPanel !== panel) return;
      for (const m of all) {
        const text = missionText(m.code);
        const item = panel.add('li', { className: `mission-${m.status.toLowerCase()}` }, list);
        const locked = m.status === 'LOCKED';
        panel.add('span', { textContent: `${m.seq}. ${locked ? '???' : text.title}` }, item);
        panel.add(
          'span',
          {
            className: 'dim',
            textContent: locked
              ? ` ${STATUS_LABEL[m.status]}`
              : ` ${STATUS_LABEL[m.status]}${m.status === 'IN_PROGRESS' ? ` ${m.progress}/${m.count}` : ''}`,
          },
          item,
        );
        if (!locked && m.status !== 'COMPLETED') {
          panel.add(
            'div',
            { className: 'dim', textContent: `${text.goal} — ${rewardText(m.reward)}` },
            item,
          );
        }
      }
    } catch (error) {
      if (!this.alive || this.missionPanel !== panel) return;
      message.show(error instanceof ApiError ? error.message : '미션을 불러오지 못했습니다');
    }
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

  /**
   * 서버에서 학생을 다시 읽는다. 이미 읽는 중이면 끝난 뒤 한 번 더 읽는다
   * (보상 직후의 요청이 그 전에 출발한 조회에 묻혀 옛 값이 남지 않게).
   */
  async load(): Promise<void> {
    if (this.loading) {
      this.reloadAfter = true;
      return;
    }
    this.loading = true;
    this.reloadAfter = false;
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
      if (this.reloadAfter && this.alive) void this.load();
    }
  }

  /** 미션 목록이 열려 있으면 닫는다 (NPC 미션 패널과 겹치지 않게, 옛 상태가 남지 않게) */
  closeMissions(): void {
    this.missionPanel?.root.remove();
    this.missionPanel = null;
  }

  /** 상점·선택 패널이 열린 동안 미션·가방·연습장을 잠근다 (잠글 때 열린 HUD 패널도 닫는다) */
  setLocked(locked: boolean): void {
    if (locked) this.closePanels();
    for (const b of this.lockable) b.disabled = locked;
  }

  /** 미션 목록·가방을 모두 닫는다 (NPC 대화·상점·쉼터 패널을 열기 전에) */
  closePanels(): void {
    this.closeMissions();
    this.bagPanel?.close();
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
