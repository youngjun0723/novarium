// 앱에서 쓰는 API 함수. 씬은 여기서만 서버를 부른다 (CLAUDE.md: 서버 호출은 src/api를 통해서만).
import { createHttp } from './http';
import { createTokenStore } from './tokens';
import type { Appearance, Element, Student, TokenResponse } from './types';

export { ApiError } from './http';
export type { Appearance, Element, Student } from './types';

function safeLocalStorage(): Storage | null {
  try {
    return window.localStorage;
  } catch {
    return null;
  }
}

const tokens = createTokenStore(safeLocalStorage());
// 개발 서버는 vite.config.ts의 프록시로 /api를 백엔드(8080)에 넘긴다
const http = createHttp({ fetch: (input, init) => window.fetch(input, init), tokens });

export const auth = {
  isLoggedIn(): boolean {
    return tokens.get() !== null;
  },

  async signup(email: string, password: string): Promise<void> {
    await http.post('/api/v1/auth/signup', { email, password }, { auth: false });
  },

  async login(email: string, password: string): Promise<void> {
    const res = await http.post<TokenResponse>(
      '/api/v1/auth/login',
      { email, password },
      { auth: false },
    );
    tokens.set({ accessToken: res.accessToken, refreshToken: res.refreshToken });
  },

  /** 이 기기에서 로그아웃 (서버의 리프레시 토큰 폐기 API는 후속) */
  logout(): void {
    tokens.clear();
  },
};

export const students = {
  me(): Promise<Student> {
    return http.get<Student>('/api/v1/students/me');
  },

  create(name: string, mainElement: Element, appearance: Appearance): Promise<Student> {
    return http.post<Student>('/api/v1/students', { name, mainElement, appearance });
  },
};
