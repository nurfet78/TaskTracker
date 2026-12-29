const BASE_URL: string = import.meta.env.VITE_API_BASE_URL ?? '';

/** Формат ошибок backend: GlobalExceptionHandler (RFC 9457 ProblemDetail). */
export interface FieldError {
  field: string;
  message: string;
  rejectedValue?: unknown;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  errorCode?: string;
  fieldErrors?: FieldError[];
}

export class ApiError extends Error {
  readonly status: number;
  readonly problem?: ProblemDetail;

  constructor(status: number, message: string, problem?: ProblemDetail) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.problem = problem;
  }

  get fieldErrors(): FieldError[] {
    return this.problem?.fieldErrors ?? [];
  }
}

type Params = Record<string, string | number | boolean | null | undefined>;

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  params?: Params;
  signal?: AbortSignal;
  /**
   * Не вызывать глобальный обработчик 401. Нужно для запросов авторизации
   * (/api/auth/me, /api/auth/login, /api/auth/logout), где 401 — ожидаемый ответ.
   */
  skipUnauthorizedHandler?: boolean;
}

// ---------------------------------------------------------------------------
// Реакция на истечение сессии
// ---------------------------------------------------------------------------

type UnauthorizedHandler = () => void;

let unauthorizedHandler: UnauthorizedHandler | null = null;

/** Регистрирует обработчик, который вызывается при 401 на защищённом запросе. */
export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

// ---------------------------------------------------------------------------
// CSRF-токен (сессионная авторизация Spring Security)
// ---------------------------------------------------------------------------

interface CsrfToken {
  token: string;
  headerName: string;
}

let csrfToken: CsrfToken | null = null;

/** Сбрасывает закешированный CSRF-токен (после входа, выхода или ротации сессии). */
export function resetCsrfToken(): void {
  csrfToken = null;
}

const CSRF_ENDPOINT = '/api/auth/csrf';

async function fetchCsrfToken(signal?: AbortSignal): Promise<CsrfToken> {
  if (csrfToken) return csrfToken;

  let response: Response;
  try {
    response = await fetch(`${BASE_URL}${CSRF_ENDPOINT}`, {
      method: 'GET',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
      signal,
    });
  } catch (e) {
    if (e instanceof DOMException && e.name === 'AbortError') throw e;
    throw new ApiError(0, 'Не удалось связаться с сервером. Проверьте, что backend запущен.');
  }

  if (!response.ok) {
    throw new ApiError(response.status, `Не удалось получить CSRF-токен (${response.status})`);
  }

  const data = (await response.json()) as Partial<CsrfToken>;
  if (!data.token || !data.headerName) {
    throw new ApiError(0, 'Сервер вернул некорректный CSRF-токен');
  }

  csrfToken = { token: data.token, headerName: data.headerName };
  return csrfToken;
}

// ---------------------------------------------------------------------------
// Запросы
// ---------------------------------------------------------------------------

function buildUrl(path: string, params?: Params): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params ?? {})) {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value));
    }
  }
  const qs = search.toString();
  return `${BASE_URL}${path}${qs ? `?${qs}` : ''}`;
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', body, params, signal, skipUnauthorizedHandler = false } = options;
  const requiresCsrf = method !== 'GET';
  const url = buildUrl(path, params);

  // Повтор возможен один раз: если сервер отклонил устаревший CSRF-токен,
  // получаем новый и повторяем запрос.
  let attempt = 0;

  for (;;) {
    let csrfHeader: Record<string, string> = {};
    if (requiresCsrf) {
      const csrf = await fetchCsrfToken(signal);
      csrfHeader = { [csrf.headerName]: csrf.token };
    }

    let response: Response;
    try {
      response = await fetch(url, {
        method,
        credentials: 'same-origin',
        signal,
        headers: {
          Accept: 'application/json, application/problem+json',
          ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
          ...csrfHeader,
        },
        body: body !== undefined ? JSON.stringify(body) : undefined,
      });
    } catch (e) {
      if (e instanceof DOMException && e.name === 'AbortError') throw e;
      throw new ApiError(0, 'Не удалось связаться с сервером. Проверьте, что backend запущен.');
    }

    if (response.status === 204) return undefined as T;

    const text = await response.text();
    let data: unknown;
    try {
      data = text ? JSON.parse(text) : undefined;
    } catch {
      data = undefined;
    }

    if (!response.ok) {
      const problem = data as ProblemDetail | undefined;

      if (response.status === 403 && problem?.errorCode === 'CSRF' && requiresCsrf && attempt === 0) {
        attempt += 1;
        resetCsrfToken();
        continue;
      }

      if (response.status === 401 && !skipUnauthorizedHandler) {
        unauthorizedHandler?.();
      }

      throw new ApiError(
        response.status,
        problem?.detail || problem?.title || `Ошибка сервера (${response.status})`,
        problem,
      );
    }

    return data as T;
  }
}
