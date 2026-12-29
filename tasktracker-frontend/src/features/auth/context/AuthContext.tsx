import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { setUnauthorizedHandler } from '../../../lib/api-client';
import { authApi, type AuthUser } from '../api/auth.api';

export type AuthStatus = 'loading' | 'authenticated' | 'unauthenticated';

interface AuthContextValue {
  status: AuthStatus;
  user: AuthUser | null;
  login: (username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

/**
 * Централизованное состояние авторизации.
 *
 * - Один раз за время жизни приложения проверяет сессию через GET /api/auth/me.
 * - При 401 на любом защищённом запросе (истечение сессии) переводит состояние в
 *   'unauthenticated' — RequireAuth перенаправит на /login.
 * - Держит в памяти CSRF-токен (см. lib/api-client.ts).
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [status, setStatus] = useState<AuthStatus>('loading');
  const [user, setUser] = useState<AuthUser | null>(null);

  const clearSession = useCallback(() => {
    setUser(null);
    setStatus('unauthenticated');
    queryClient.clear();
  }, [queryClient]);

  // Проверка текущей сессии при загрузке приложения (один раз, не на каждый переход).
  useEffect(() => {
    const controller = new AbortController();

    authApi
      .me(controller.signal)
      .then((me) => {
        if (controller.signal.aborted) return;
        if (me.authenticated) {
          setUser(me);
          setStatus('authenticated');
        } else {
          clearSession();
        }
      })
      .catch(() => {
        // 401 (нет сессии) или сетевая ошибка — пользователь не авторизован.
        if (!controller.signal.aborted) clearSession();
      });

    return () => controller.abort();
  }, [clearSession]);

  // Глобальная реакция на истечение сессии: 401 на любом запросе -> на страницу входа.
  useEffect(() => {
    setUnauthorizedHandler(clearSession);
    return () => setUnauthorizedHandler(null);
  }, [clearSession]);

  const login = useCallback(
    async (username: string, password: string) => {
      const me = await authApi.login(username, password);
      queryClient.clear();
      setUser(me);
      setStatus('authenticated');
    },
    [queryClient],
  );

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      clearSession();
    }
  }, [clearSession]);

  const value = useMemo<AuthContextValue>(
    () => ({ status, user, login, logout }),
    [status, user, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth должен использоваться внутри AuthProvider');
  return ctx;
}
