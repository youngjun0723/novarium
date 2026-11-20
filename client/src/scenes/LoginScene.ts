import Phaser from 'phaser';
import { ApiError, auth, students } from '../api';
import { GAME_HEIGHT, GAME_WIDTH } from '../config';
import { Panel, busy } from '../ui/overlay';

/** 로그인·회원가입. 성공하면 학생이 있으면 본관, 없으면 아바타 생성으로 */
export class LoginScene extends Phaser.Scene {
  constructor() {
    super('Login');
  }

  create(): void {
    this.add.graphics().fillStyle(0x15132a).fillRect(0, 0, GAME_WIDTH, GAME_HEIGHT);

    const panel = new Panel(this, 'center');
    panel.add('h1', { textContent: '노바리움 마법학교' });
    const email = panel.input('이메일', {
      type: 'email',
      autocomplete: 'username',
      maxLength: 255,
    });
    const password = panel.input('비밀번호', {
      type: 'password',
      autocomplete: 'current-password',
      maxLength: 64,
    });
    const message = panel.message();
    const row = panel.add('div', { className: 'row' });
    const loginButton = panel.button('로그인', () => void submit('login'), 'primary', row);
    const signupButton = panel.button('회원가입', () => void submit('signup'), '', row);

    // 버튼 잠금만으로는 Enter 연타를 못 막으므로 진행 중 플래그를 따로 둔다
    let submitting = false;
    const submit = async (mode: 'login' | 'signup') => {
      if (submitting) return;
      message.clear();
      if (!email.value || !password.value) {
        message.show('이메일과 비밀번호를 입력해 주세요');
        return;
      }
      submitting = true;
      let signedUp = false;
      try {
        await busy([loginButton, signupButton], async () => {
          if (mode === 'signup') {
            await auth.signup(email.value, password.value);
            signedUp = true;
          }
          await auth.login(email.value, password.value);
        });
        await this.enterGame();
      } catch (error) {
        if (signedUp) {
          // 가입은 됐는데 로그인만 실패 → 다시 가입을 누르면 '이미 가입된 이메일'이 나오므로 안내
          message.show('가입은 완료됐습니다. 로그인을 눌러 주세요', 'info');
        } else {
          message.showError(error);
        }
      } finally {
        submitting = false;
      }
    };

    password.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') void submit('login');
    });
    email.focus();
  }

  private async enterGame(): Promise<void> {
    try {
      await students.me();
      this.scene.start('World');
    } catch (error) {
      if (error instanceof ApiError && error.code === 'STUDENT_NOT_FOUND') {
        this.scene.start('Avatar');
      } else {
        throw error;
      }
    }
  }
}
