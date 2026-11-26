// 서버 호출용 fetch 래퍼. 씬은 이 모듈(또는 src/api의 함수)을 통해서만 서버를 부른다.
import type { TokenStore, Tokens } from './tokens';

/** 서버의 { code, message, details } 에러 응답 */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly details: Record<string, unknown>;

  constructor(
    status: number,
    code: string,
    message: string,
    details: Record<string, unknown> = {},
  ) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

export interface RequestOptions {
  /** false면 Authorization 헤더를 붙이지 않고 401에도 리프레시하지 않는다 (로그인·가입용) */
  auth?: boolean;
}

export interface Http {
  get<T>(path: string, options?: RequestOptions): Promise<T>;
  post<T>(path: string, body: unknown, options?: RequestOptions): Promise<T>;
  /** 리소스 전체 교체 (예: 펫 파티 편성) */
  put<T>(path: string, body: unknown, options?: RequestOptions): Promise<T>;
}

interface HttpConfig {
  fetch: typeof fetch;
  tokens: TokenStore;
  baseUrl?: string;
}

const REFRESH_PATH = '/api/v1/auth/refresh';
const LOGOUT_PATH = '/api/v1/auth/logout';

type RefreshOutcome = 'ok' | 'rejected' | 'transient';

export function createHttp({ fetch: doFetch, tokens, baseUrl = '' }: HttpConfig): Http {
  // 진행 중인 리프레시. 동시에 여러 요청이 401을 받아도 리프레시는 한 번만 보낸다
  // (서버는 같은 리프레시 토큰의 두 번째 사용을 거절하므로)
  let refreshing: Promise<RefreshOutcome> | null = null;

  async function send(
    method: string,
    path: string,
    body: unknown,
    access: string | undefined,
  ): Promise<Response> {
    const headers = new Headers({ Accept: 'application/json' });
    if (body !== undefined) headers.set('Content-Type', 'application/json');
    if (access) headers.set('Authorization', `Bearer ${access}`);
    try {
      return await doFetch(baseUrl + path, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch {
      throw new ApiError(0, 'NETWORK_ERROR', '서버에 연결할 수 없습니다');
    }
  }

  /**
   * ok: 새 토큰 저장. rejected: 서버가 리프레시 토큰을 거절(→ 로그인 필요). transient: 네트워크·5xx 같은 일시 장애
   * (토큰은 그대로 두고 나중에 다시 시도할 수 있게).
   */
  async function refresh(): Promise<RefreshOutcome> {
    const current = tokens.get();
    if (!current) return 'rejected';
    let res: Response;
    try {
      res = await send('POST', REFRESH_PATH, { refreshToken: current.refreshToken }, undefined);
    } catch {
      return 'transient';
    }
    if (res.status === 400 || res.status === 401 || res.status === 403) {
      // 그사이 다른 탭이 새 토큰을 저장했다면 그건 지우지 않는다
      if (tokens.get()?.refreshToken === current.refreshToken) tokens.clear();
      return 'rejected';
    }
    if (!res.ok) return 'transient';
    let data: Tokens;
    try {
      data = (await res.json()) as Tokens;
    } catch {
      return 'transient';
    }
    // 응답을 기다리는 동안 로그아웃했으면 토큰을 되살리지 않는다. 서버는 이미 새 토큰을 발급했으므로 그것도 폐기를 요청한다
    // — 로그아웃은 옛 토큰(이미 회전됨)을 보냈을 테니, 그냥 버리면 새 토큰이 서버에 살아 남는다 (M9-1 리뷰). 실패는 무시(만료되면 끝)
    if (tokens.get() === null) {
      void send('POST', LOGOUT_PATH, { refreshToken: data.refreshToken }, undefined).catch(
        () => {},
      );
      return 'rejected';
    }
    tokens.set({ accessToken: data.accessToken, refreshToken: data.refreshToken });
    return 'ok';
  }

  function refreshOnce(): Promise<RefreshOutcome> {
    refreshing ??= refresh().finally(() => {
      refreshing = null;
    });
    return refreshing;
  }

  async function request<T>(
    method: string,
    path: string,
    body: unknown,
    options: RequestOptions,
  ): Promise<T> {
    const auth = options.auth ?? true;
    const usedAccess = auth ? tokens.get()?.accessToken : undefined;
    let res = await send(method, path, body, usedAccess);
    if (res.status === 401 && usedAccess) {
      const latest = tokens.get()?.accessToken;
      if (latest && latest !== usedAccess) {
        // 다른 탭(또는 동시 요청)이 이미 회전시켰다 → 리프레시 없이 새 토큰으로
        res = await send(method, path, body, latest);
      } else if (latest) {
        const outcome = await refreshOnce();
        if (outcome === 'ok') {
          res = await send(method, path, body, tokens.get()?.accessToken);
        } else if (outcome === 'transient') {
          throw new ApiError(
            0,
            'NETWORK_ERROR',
            '서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요',
          );
        }
        // rejected면 원래 401을 그대로 던진다 (토큰은 refresh가 정리)
      }
    }
    if (!res.ok) throw await toApiError(res);
    if (res.status === 204) return undefined as T;
    return (await res.json()) as T;
  }

  return {
    get: (path, options = {}) => request('GET', path, undefined, options),
    post: (path, body, options = {}) => request('POST', path, body, options),
    put: (path, body, options = {}) => request('PUT', path, body, options),
  };
}

async function toApiError(res: Response): Promise<ApiError> {
  try {
    const data = (await res.json()) as {
      code?: string;
      message?: string;
      details?: Record<string, unknown>;
    };
    return new ApiError(
      res.status,
      data.code ?? 'UNKNOWN',
      data.message ?? '요청에 실패했습니다',
      data.details ?? {},
    );
  } catch {
    return new ApiError(res.status, 'UNKNOWN', '요청에 실패했습니다');
  }
}
