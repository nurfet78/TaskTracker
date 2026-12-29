import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router';
import { Spinner } from '../../../components/ui/Button';
import { useAuth } from '../context/AuthContext';

/**
 * Защита маршрутов: пока состояние авторизации неизвестно — показываем загрузку,
 * неавторизованного пользователя перенаправляем на /login (запоминая исходный адрес).
 */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { status } = useAuth();
  const location = useLocation();

  if (status === 'loading') {
    return (
      <div
        className="flex min-h-screen items-center justify-center bg-slate-50 text-slate-500"
        role="status"
        aria-live="polite"
      >
        <Spinner className="h-6 w-6" />
        <span className="sr-only">Проверка авторизации…</span>
      </div>
    );
  }

  if (status === 'unauthenticated') {
    const from = `${location.pathname}${location.search}`;
    return <Navigate to="/login" replace state={{ from }} />;
  }

  return <>{children}</>;
}
