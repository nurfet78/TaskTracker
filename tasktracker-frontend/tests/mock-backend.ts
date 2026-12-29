/**
 * Мини-эмуляция backend для frontend-тестов: реализует контракт /api/auth/*
 * (сессия + CSRF через заголовок X-XSRF-TOKEN) и /api/v1/tasks.
 * Подменяет globalThis.fetch.
 */
import { vi } from 'vitest';

export interface MockBackendOptions {
  authenticated?: boolean;
  username?: string;
  password?: string;
}

type Handler = (url: URL, init: RequestInit | undefined) => Response | Promise<Response>;

export interface MockBackend {
  fetch: ReturnType<typeof vi.fn>;
  state: {
    authenticated: boolean;
    csrfToken: string;
    sessionAlive: boolean;
    csrfCounter: number;
    requests: string[];
  };
  /** Сделать сессию «истёкшей»: /api/auth/me и защищённые API начнут отвечать 401. */
  expireSession: () => void;
  /** Принудительно сменить CSRF-токен (имитация ротации). */
  rotateCsrf: () => void;
  restore: () => void;
}

function json(status: number, body: unknown, contentType = 'application/problem+json'): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': contentType },
  });
}

const problem = (status: number, errorCode: string, title: string, detail: string) =>
  json(status, {
    type: `/error/${errorCode}`,
    title,
    status,
    detail,
    errorCode: errorCode.toUpperCase(),
    timestamp: new Date().toISOString(),
  });

const unauthorized = () =>
  problem(401, 'unauthorized', 'Требуется авторизация', 'Необходимо войти в систему для доступа к этому ресурсу');

const csrfDenied = () =>
  problem(403, 'csrf', 'Ошибка CSRF-защиты', 'CSRF-токен отсутствует или недействителен');

const TASKS_PAGE = {
  content: [
    {
      id: 1,
      title: 'Изучить Spring Security',
      description: 'Разобраться с SecurityFilterChain и настройкой авторизации.',
      status: 'NEW',
      priority: 'HIGH',
      createdAt: '2026-11-20T06:00:00Z',
      updatedAt: '2026-11-20T06:00:00Z',
      completedAt: null,
    },
  ],
  page: 0,
  size: 12,
  totalElements: 1,
  totalPages: 1,
  last: true,
};

export function createMockBackend(options: MockBackendOptions = {}): MockBackend {
  const username = options.username ?? 'admin';
  const password = options.password ?? 'admin';

  const state = {
    authenticated: options.authenticated ?? false,
    csrfToken: 'csrf-token-1',
    sessionAlive: options.authenticated ?? false,
    csrfCounter: 1,
    requests: [] as string[],
  };

  const isSafeMethod = (method: string) => method === 'GET' || method === 'HEAD' || method === 'OPTIONS';

  function csrfMatches(init: RequestInit | undefined): boolean {
    const headers = new Headers(init?.headers);
    return headers.get('X-XSRF-TOKEN') === state.csrfToken;
  }

  const handler: Handler = (url, init) => {
    const method = (init?.method ?? 'GET').toUpperCase();
    const path = url.pathname;

    // --- CSRF -----------------------------------------------------------
    if (path === '/api/auth/csrf' && method === 'GET') {
      return json(200, { token: state.csrfToken, headerName: 'X-XSRF-TOKEN' }, 'application/json');
    }

    // --- login ------------------------------------------------------------
    if (path === '/api/auth/login' && method === 'POST') {
      if (!csrfMatches(init)) return csrfDenied();

      const body = JSON.parse(String(init?.body ?? '{}')) as { username?: string; password?: string };
      if (body.username !== username || body.password !== password) {
        return problem(401, 'invalid_credentials', 'Ошибка авторизации', 'Неверное имя пользователя или пароль');
      }

      state.authenticated = true;
      state.sessionAlive = true;
      state.csrfCounter += 1;
      state.csrfToken = `csrf-token-${state.csrfCounter}`;
      return json(200, { authenticated: true, username, roles: ['ROLE_USER'] }, 'application/json');
    }

    // --- me -----------------------------------------------------------------
    if (path === '/api/auth/me' && method === 'GET') {
      if (!state.authenticated || !state.sessionAlive) return unauthorized();
      return json(200, { authenticated: true, username, roles: ['ROLE_USER'] }, 'application/json');
    }

    // --- logout ------------------------------------------------------------
    if (path === '/api/auth/logout' && method === 'POST') {
      if (!csrfMatches(init)) return csrfDenied();
      if (!state.authenticated || !state.sessionAlive) return unauthorized();

      state.authenticated = false;
      state.sessionAlive = false;
      state.csrfCounter += 1;
      state.csrfToken = `csrf-token-${state.csrfCounter}`;
      return new Response(null, { status: 204 });
    }

    // --- tasks ------------------------------------------------------------
    if (path.startsWith('/api/')) {
      if (!state.authenticated || !state.sessionAlive) return unauthorized();
      if (!isSafeMethod(method) && !csrfMatches(init)) return csrfDenied();

      if (path === '/api/v1/tasks' && method === 'GET') {
        return json(200, TASKS_PAGE, 'application/json');
      }
      if (path === '/api/v1/tasks' && method === 'POST') {
        const body = JSON.parse(String(init?.body ?? '{}')) as { title?: string };
        return json(201, { ...TASKS_PAGE.content[0], id: 2, title: body.title ?? 'Задача' }, 'application/json');
      }
      if (path === '/api/v1/tasks/1' && method === 'GET') {
        return json(200, TASKS_PAGE.content[0], 'application/json');
      }
      return json(404, { type: '/error/not_found', status: 404, detail: 'Не найдено', errorCode: 'NOT_FOUND' });
    }

    return json(404, { status: 404, detail: 'Not Found' });
  };

  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const raw = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
    const url = new URL(raw, 'http://localhost');
    state.requests.push(`${(init?.method ?? 'GET').toUpperCase()} ${url.pathname}`);
    return handler(url, init);
  });

  const originalFetch = globalThis.fetch;
  globalThis.fetch = fetchMock as unknown as typeof fetch;

  return {
    fetch: fetchMock,
    state,
    expireSession: () => {
      state.sessionAlive = false;
    },
    rotateCsrf: () => {
      state.csrfCounter += 1;
      state.csrfToken = `csrf-token-${state.csrfCounter}`;
    },
    restore: () => {
      globalThis.fetch = originalFetch;
    },
  };
}
