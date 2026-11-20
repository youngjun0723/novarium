// 로그인 토큰 저장소. 새로고침해도 로그인이 유지되도록 localStorage에 둔다.
// 트레이드오프: XSS가 생기면 스크립트가 토큰을 읽을 수 있다 (httpOnly 쿠키는 서버 변경이 필요해 MVP에서는 보류).
// 그래서 access 토큰은 30분으로 짧고, 리프레시 토큰은 회전·재사용 탐지로 서버에서 막는다.

export interface Tokens {
  accessToken: string;
  refreshToken: string;
}

export type KeyValueStorage = Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>;

export interface TokenStore {
  get(): Tokens | null;
  set(tokens: Tokens): void;
  clear(): void;
}

const KEY = 'novarium.auth';

/**
 * get()은 매번 저장소를 다시 읽는다. 탭이 여러 개면 다른 탭이 리프레시로 토큰을 회전시킬 수 있는데, 옛 토큰을 메모리에 붙잡고
 * 있으면 서버가 재사용(탈취)으로 판단해 모든 세션을 끊는다.
 * 저장소가 없거나 막혀 있으면(사생활 보호 모드 등) 이번 접속 동안만 메모리로 동작한다.
 */
export function createTokenStore(storage: KeyValueStorage | null): TokenStore {
  let memory: Tokens | null = null;
  let storageWorks = storage !== null;

  return {
    get() {
      if (storageWorks && storage) {
        try {
          const raw = storage.getItem(KEY);
          if (raw === null) return null;
          const parsed: unknown = JSON.parse(raw);
          return isTokens(parsed) ? parsed : null;
        } catch {
          // 깨진 JSON은 없는 것으로 본다
          return null;
        }
      }
      return memory;
    },
    set(tokens) {
      memory = tokens;
      if (!storageWorks || !storage) return;
      try {
        storage.setItem(KEY, JSON.stringify(tokens));
      } catch {
        storageWorks = false;
      }
    },
    clear() {
      memory = null;
      if (!storageWorks || !storage) return;
      try {
        storage.removeItem(KEY);
      } catch {
        storageWorks = false;
      }
    },
  };
}

function isTokens(value: unknown): value is Tokens {
  return (
    typeof value === 'object' &&
    value !== null &&
    typeof (value as Tokens).accessToken === 'string' &&
    typeof (value as Tokens).refreshToken === 'string'
  );
}
