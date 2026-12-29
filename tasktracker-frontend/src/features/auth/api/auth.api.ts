import { apiRequest, resetCsrfToken } from '../../../lib/api-client';

export interface AuthUser {
  authenticated: boolean;
  username: string;
  roles: string[];
}

export const authApi = {
  /** Проверка текущей сессии. 401 — ожидаемый ответ для неавторизованного пользователя. */
  me: (signal?: AbortSignal) =>
    apiRequest<AuthUser>('/api/auth/me', { signal, skipUnauthorizedHandler: true }),

  login: async (username: string, password: string) => {
    const user = await apiRequest<AuthUser>('/api/auth/login', {
      method: 'POST',
      body: { username, password },
      skipUnauthorizedHandler: true,
    });
    // После входа сервер сбрасывает старый CSRF-токен — следующий запрос получит новый.
    resetCsrfToken();
    return user;
  },

  logout: async () => {
    try {
      await apiRequest<void>('/api/auth/logout', { method: 'POST', skipUnauthorizedHandler: true });
    } finally {
      resetCsrfToken();
    }
  },
};
