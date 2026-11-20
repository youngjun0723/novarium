import Phaser from 'phaser';
import { ApiError, auth, students } from '../api';
import type { TitleData } from './TitleScene';

/**
 * 시작 씬. 저장된 토큰이 있으면 내 학생을 조회해 바로 이어서 시작한다 (새로고침해도 로그인 유지).
 * 학생이 있으면 본관, 없으면 아바타 생성, 토큰이 만료·폐기됐으면 타이틀.
 */
export class BootScene extends Phaser.Scene {
  constructor() {
    super('Boot');
  }

  create(): void {
    // 장소 이동 전환은 다른 씬 위에 계속 떠 있는 Transition 씬이 맡는다
    if (!this.scene.isActive('Transition')) this.scene.launch('Transition');
    if (!auth.isLoggedIn()) {
      this.scene.start('Title');
      return;
    }
    students
      .me()
      .then(() => this.scene.start('World'))
      .catch((error: unknown) => {
        if (error instanceof ApiError && error.code === 'STUDENT_NOT_FOUND') {
          this.scene.start('Avatar');
          return;
        }
        // 401이면 토큰은 이미 정리됐다. 그 밖(네트워크·5xx)은 토큰을 그대로 두고 타이틀에서 다시 시도하게 한다
        const notice =
          error instanceof ApiError && error.status === 401
            ? '다시 로그인해 주세요'
            : '서버에 연결할 수 없습니다. 클릭해서 다시 시도';
        this.scene.start('Title', { notice } satisfies TitleData);
      });
  }
}
