// 로그아웃 순서 (M9-1). 서버 호출이 실패해도 이 기기에서는 반드시 로그아웃된다.
import type { TokenStore } from './tokens';

export const LOGOUT_PATH = '/api/v1/auth/logout';

/** 리프레시 토큰을 서버에 보내 폐기한다. access 토큰은 붙이지 않는다 (만료돼 있어도 되게) */
export type PostLogout = (path: string, body: { refreshToken: string }) => Promise<unknown>;

/**
 * 1) 지금 저장된 토큰을 읽는다 — 다른 탭이 회전시켰을 수 있으니 저장소에서 다시 읽은 최신 값으로.
 * 2) 먼저 이 기기의 토큰을 지운다 — 서버가 느리거나 실패해도 화면은 바로 로그아웃.
 * 3) 서버에 폐기를 요청한다. 실패는 삼킨다: 남은 리프레시 토큰은 만료되면 끝나고, 서버가 만료 행을 정리한다.
 */
export async function logout(tokens: TokenStore, post: PostLogout): Promise<void> {
  const current = tokens.get();
  tokens.clear();
  if (current === null) return;
  try {
    await post(LOGOUT_PATH, { refreshToken: current.refreshToken });
  } catch {
    // 네트워크 오류 등 — 이 기기에서는 이미 로그아웃됐다
  }
}
