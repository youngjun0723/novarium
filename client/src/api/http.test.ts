import { describe, expect, it, vi } from 'vitest';
import { ApiError, createHttp } from './http';
import { createTokenStore, type KeyValueStorage } from './tokens';

function memoryStorage(): KeyValueStorage {
  const map = new Map<string, string>();
  return {
    getItem: (k) => map.get(k) ?? null,
    setItem: (k, v) => void map.set(k, v),
    removeItem: (k) => void map.delete(k),
  };
}

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

function setup(responder: (url: string, init: RequestInit) => Response | Promise<Response>) {
  const tokens = createTokenStore(memoryStorage());
  const fetchMock = vi.fn((url: string, init: RequestInit) =>
    Promise.resolve(responder(url, init)),
  );
  const http = createHttp({ fetch: fetchMock as unknown as typeof fetch, tokens });
  return { http, tokens, fetchMock };
}

const authHeader = (init: RequestInit) => new Headers(init.headers).get('Authorization');

describe('createHttp', () => {
  it('저장된 access 토큰을 Bearer로 붙인다', async () => {
    const { http, tokens, fetchMock } = setup(() => json(200, { ok: true }));
    tokens.set({ accessToken: 'A1', refreshToken: 'R1' });

    await http.get('/api/v1/students/me');

    expect(authHeader(fetchMock.mock.calls[0][1])).toBe('Bearer A1');
  });

  it('인증 API에는 토큰을 붙이지 않는다', async () => {
    const { http, tokens, fetchMock } = setup(() => json(200, {}));
    tokens.set({ accessToken: 'A1', refreshToken: 'R1' });

    await http.post('/api/v1/auth/login', { email: 'a', password: 'b' }, { auth: false });

    expect(authHeader(fetchMock.mock.calls[0][1])).toBeNull();
  });

  it('401이면 리프레시로 토큰을 바꾸고 원래 요청을 한 번 다시 보낸다', async () => {
    const { http, tokens, fetchMock } = setup((url, init) => {
      if (url.endsWith('/auth/refresh')) {
        return json(200, {
          accessToken: 'A2',
          refreshToken: 'R2',
          tokenType: 'Bearer',
          expiresIn: 1800,
        });
      }
      return authHeader(init) === 'Bearer A2'
        ? json(200, { name: '루미' })
        : json(401, { code: 'UNAUTHORIZED', message: 'x', details: {} });
    });
    tokens.set({ accessToken: 'A1', refreshToken: 'R1' });

    const me = await http.get<{ name: string }>('/api/v1/students/me');

    expect(me.name).toBe('루미');
    expect(tokens.get()).toEqual({ accessToken: 'A2', refreshToken: 'R2' });
    expect(fetchMock).toHaveBeenCalledTimes(3);
  });

  it('동시에 여러 요청이 401을 받아도 리프레시는 한 번만 보낸다', async () => {
    let refreshCalls = 0;
    const { http, tokens } = setup((url, init) => {
      if (url.endsWith('/auth/refresh')) {
        refreshCalls++;
        return json(200, {
          accessToken: 'A2',
          refreshToken: 'R2',
          tokenType: 'Bearer',
          expiresIn: 1800,
        });
      }
      return authHeader(init) === 'Bearer A2'
        ? json(200, {})
        : json(401, { code: 'UNAUTHORIZED', message: 'x', details: {} });
    });
    tokens.set({ accessToken: 'A1', refreshToken: 'R1' });

    await Promise.all([http.get('/a'), http.get('/b'), http.get('/c')]);

    // 서버는 같은 리프레시 토큰의 두 번째 사용을 거절하므로 한 번만 보내야 한다
    expect(refreshCalls).toBe(1);
  });

  it('리프레시도 실패하면 토큰을 지우고 UNAUTHORIZED를 던진다', async () => {
    const { http, tokens } = setup((url) =>
      url.endsWith('/auth/refresh')
        ? json(401, { code: 'INVALID_REFRESH_TOKEN', message: '다시 로그인해 주세요', details: {} })
        : json(401, { code: 'UNAUTHORIZED', message: 'x', details: {} }),
    );
    tokens.set({ accessToken: 'A1', refreshToken: 'R1' });

    await expect(http.get('/api/v1/students/me')).rejects.toMatchObject({ status: 401 });
    expect(tokens.get()).toBeNull();
  });

  it('서버 에러 본문을 ApiError(code, message, details)로 바꾼다', async () => {
    const { http } = setup(() =>
      json(400, {
        code: 'VALIDATION_FAILED',
        message: '입력값이 올바르지 않습니다',
        details: { name: '2~12자' },
      }),
    );

    const error = await http.post('/api/v1/students', {}).catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({
      status: 400,
      code: 'VALIDATION_FAILED',
      message: '입력값이 올바르지 않습니다',
      details: { name: '2~12자' },
    });
  });

  it('서버에 닿지 못하면 NETWORK_ERROR', async () => {
    const tokens = createTokenStore(memoryStorage());
    const http = createHttp({
      fetch: (() => Promise.reject(new TypeError('Failed to fetch'))) as unknown as typeof fetch,
      tokens,
    });

    await expect(http.get('/x')).rejects.toMatchObject({ code: 'NETWORK_ERROR' });
  });

  it('리프레시가 네트워크 오류·5xx로 실패하면 토큰을 지우지 않는다 (일시 장애로 로그아웃시키지 않음)', async () => {
    const { http, tokens } = setup((url) =>
      url.endsWith('/auth/refresh')
        ? json(503, { code: 'INTERNAL_ERROR', message: '서버 오류', details: {} })
        : json(401, { code: 'UNAUTHORIZED', message: 'x', details: {} }),
    );
    tokens.set({ accessToken: 'A1', refreshToken: 'R1' });

    await expect(http.get('/api/v1/students/me')).rejects.toMatchObject({ code: 'NETWORK_ERROR' });
    expect(tokens.get()).toEqual({ accessToken: 'A1', refreshToken: 'R1' });
  });

  it('다른 탭이 이미 토큰을 바꿨으면 리프레시 없이 새 토큰으로 다시 보낸다', async () => {
    const storage = memoryStorage();
    const tabA = createTokenStore(storage);
    const tabB = createTokenStore(storage);
    let refreshCalls = 0;
    const fetchMock = vi.fn((url: string, init: RequestInit) => {
      if (url.endsWith('/auth/refresh')) refreshCalls++;
      if (authHeader(init) === 'Bearer A1') {
        // 이 요청이 가는 사이 탭 A가 회전을 끝냈다
        tabA.set({ accessToken: 'A2', refreshToken: 'R2' });
        return Promise.resolve(json(401, { code: 'UNAUTHORIZED', message: 'x', details: {} }));
      }
      return Promise.resolve(json(200, { ok: true }));
    });
    tabA.set({ accessToken: 'A1', refreshToken: 'R1' });
    const httpB = createHttp({ fetch: fetchMock as unknown as typeof fetch, tokens: tabB });

    await httpB.get('/x');

    // 옛 R1로 리프레시하면 서버가 재사용으로 판단하므로, 보내지 않아야 한다
    expect(refreshCalls).toBe(0);
    expect(authHeader(fetchMock.mock.calls[1][1])).toBe('Bearer A2');
  });

  it('리프레시가 끝나기 전에 로그아웃했으면 새 토큰을 저장하지 않는다', async () => {
    const tokens = createTokenStore(memoryStorage());
    const fetchMock = vi.fn((url: string) => {
      if (url.endsWith('/auth/refresh')) {
        tokens.clear(); // 응답이 오기 전에 사용자가 로그아웃
        return Promise.resolve(
          json(200, {
            accessToken: 'A2',
            refreshToken: 'R2',
            tokenType: 'Bearer',
            expiresIn: 1800,
          }),
        );
      }
      return Promise.resolve(json(401, { code: 'UNAUTHORIZED', message: 'x', details: {} }));
    });
    tokens.set({ accessToken: 'A1', refreshToken: 'R1' });
    const http = createHttp({ fetch: fetchMock as unknown as typeof fetch, tokens });

    await expect(http.get('/x')).rejects.toMatchObject({ status: 401 });
    expect(tokens.get()).toBeNull();
    // 서버는 R1을 R2로 회전시켰다 — 버리기만 하면 R2가 서버에 살아 남으므로 폐기를 요청한다 (M9-1 리뷰)
    const logoutCall = fetchMock.mock.calls.find(([url]) => url.endsWith('/auth/logout'));
    expect(logoutCall).toBeDefined();
    expect(JSON.parse(String((logoutCall as unknown as [string, RequestInit])[1].body))).toEqual({
      refreshToken: 'R2',
    });
  });
});

describe('createTokenStore', () => {
  it('저장소가 깨져 있거나 형식이 틀리면 null', () => {
    const storage = memoryStorage();
    storage.setItem('novarium.auth', '{not json');
    expect(createTokenStore(storage).get()).toBeNull();
    expect(createTokenStore(null).get()).toBeNull();
  });

  it('다른 탭이 바꾼 값을 바로 읽는다 (메모리에 옛 토큰을 붙잡지 않음)', () => {
    const storage = memoryStorage();
    const tabA = createTokenStore(storage);
    const tabB = createTokenStore(storage);
    tabB.set({ accessToken: 'A1', refreshToken: 'R1' });

    tabA.set({ accessToken: 'A2', refreshToken: 'R2' });

    expect(tabB.get()).toEqual({ accessToken: 'A2', refreshToken: 'R2' });
  });

  it('저장소를 못 쓰는 환경에서도 이번 접속 동안은 메모리로 동작한다', () => {
    const tokens = createTokenStore(null);
    tokens.set({ accessToken: 'A1', refreshToken: 'R1' });
    expect(tokens.get()).toEqual({ accessToken: 'A1', refreshToken: 'R1' });
  });
});
