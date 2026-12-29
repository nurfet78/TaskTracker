import { useState } from 'react';
import { Link, Outlet } from 'react-router';
import { Button } from '../ui/Button';
import { useAuth } from '../../features/auth/context/AuthContext';

export function Layout() {
  const { user, logout } = useAuth();
  const [loggingOut, setLoggingOut] = useState(false);

  async function handleLogout() {
    if (loggingOut) return;
    setLoggingOut(true);
    try {
      await logout();
      // После logout состояние авторизации становится unauthenticated —
      // RequireAuth перенаправит на страницу входа.
    } finally {
      setLoggingOut(false);
    }
  }

  return (
    <div className="min-h-screen">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between gap-4 px-4 py-4 sm:px-6">
          <Link to="/tasks" className="text-xl font-bold tracking-tight text-slate-900">
            Task<span className="text-indigo-600">Tracker</span>
          </Link>
          <div className="flex items-center gap-2">
            {user && (
              <span className="hidden text-sm text-slate-500 sm:inline" title="Текущий пользователь">
                {user.username}
              </span>
            )}
            <Button size="sm" variant="ghost" onClick={handleLogout} loading={loggingOut}>
              Выйти
            </Button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-6 sm:px-6 sm:py-8">
        <Outlet />
      </main>
    </div>
  );
}
