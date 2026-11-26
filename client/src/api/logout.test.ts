import { describe, expect, it, vi } from 'vitest';
import { LOGOUT_PATH, logout } from './logout';
import { createTokenStore } from './tokens';

function store() {
  const tokens = createTokenStore(null);
  tokens.set({ accessToken: 'A1', refreshToken: 'R1' });
  return tokens;
}

describe('logout', () => {
  it('서버에 리프레시 토큰을 보내 폐기하고 이 기기의 토큰을 지운다', async () => {
    const tokens = store();
    const post = vi.fn().mockResolvedValue(undefined);
    await logout(tokens, post);
    expect(post).toHaveBeenCalledWith(LOGOUT_PATH, { refreshToken: 'R1' });
    expect(tokens.get()).toBeNull();
  });

  it('서버 호출 전에 먼저 지운다 (느려도 화면은 바로 로그아웃)', async () => {
    const tokens = store();
    let seenDuringCall: unknown = 'not-called';
    const post = vi.fn().mockImplementation(() => {
      seenDuringCall = tokens.get();
      return Promise.resolve();
    });
    await logout(tokens, post);
    expect(seenDuringCall).toBeNull();
  });

  it('서버가 실패해도 예외 없이 로그아웃된다', async () => {
    const tokens = store();
    const post = vi.fn().mockRejectedValue(new Error('network'));
    await expect(logout(tokens, post)).resolves.toBeUndefined();
    expect(tokens.get()).toBeNull();
  });

  it('토큰이 없으면 서버를 부르지 않는다', async () => {
    const tokens = createTokenStore(null);
    const post = vi.fn();
    await logout(tokens, post);
    expect(post).not.toHaveBeenCalled();
  });
});
