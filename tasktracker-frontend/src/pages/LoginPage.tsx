import { useRef, useState, type FormEvent } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router';
import { Button, Spinner } from '../components/ui/Button';
import { ApiError } from '../lib/api-client';
import { errorMessage } from '../lib/format';
import { useAuth } from '../features/auth/context/AuthContext';
import { loginSchema } from '../features/auth/schemas/login.schema';

type FieldErrors = {
  username?: string;
  password?: string;
};

/**
 * Адрес, куда вернуть пользователя после входа.
 * Берётся только внутренний путь, переданный RequireAuth при редиректе на /login.
 */
function redirectTarget(state: unknown): string {
  const from = (state as { from?: unknown } | null)?.from;
  if (typeof from === 'string' && from.startsWith('/') && !from.startsWith('//') && !from.startsWith('/login')) {
    return from;
  }
  return '/tasks';
}

export function LoginPage() {
  const { status, login } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const pendingRef = useRef(false);

  const target = redirectTarget(location.state);

  // Пока проверяется текущая сессия — не мигаем формой
  if (status === 'loading') {
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-50 text-slate-500" role="status">
        <Spinner className="h-6 w-6" />
        <span className="sr-only">Проверка авторизации…</span>
      </div>
    );
  }

  // Уже авторизован — на страницу входа заходить незачем
  if (status === 'authenticated') {
    return <Navigate to={target} replace />;
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (pendingRef.current) return;

    const parsed = loginSchema.safeParse({ username, password });
    if (!parsed.success) {
      const next: FieldErrors = {};
      for (const issue of parsed.error.issues) {
        const key = issue.path[0] as keyof FieldErrors;
        next[key] ??= issue.message;
      }
      setErrors(next);
      return;
    }

    setErrors({});
    setFormError(null);
    pendingRef.current = true;
    setPending(true);

    try {
      await login(parsed.data.username, parsed.data.password);
      navigate(target, { replace: true });
    } catch (err) {
      if (err instanceof ApiError && err.fieldErrors.length > 0) {
        const next: FieldErrors = {};
        for (const fe of err.fieldErrors) {
          if (fe.field === 'username' || fe.field === 'password') next[fe.field] = fe.message;
        }
        setErrors(next);
        if (!next.username && !next.password) setFormError(err.message);
      } else if (err instanceof ApiError && err.status === 401) {
        setFormError(err.message || 'Неверное имя пользователя или пароль');
      } else if (err instanceof ApiError && err.status === 403) {
        setFormError('Не удалось подтвердить запрос. Обновите страницу и попробуйте снова.');
      } else {
        setFormError(errorMessage(err));
      }
    } finally {
      pendingRef.current = false;
      setPending(false);
    }
  }

  const inputBase =
    'mt-2 block h-11 w-full rounded-lg border-0 px-3.5 text-[15px] text-slate-900 placeholder:text-slate-400 ring-1 ring-inset transition-shadow focus:ring-2 focus:outline-none disabled:bg-slate-50 disabled:text-slate-500';

  return (
    <div className="grid min-h-screen bg-white lg:grid-cols-[minmax(0,1.05fr)_minmax(0,1fr)]">
      {/* ---------------------------------------------------------------- */}
      {/* Брендовая панель (только desktop)                                 */}
      {/* ---------------------------------------------------------------- */}
      <aside className="relative hidden overflow-hidden bg-slate-950 lg:flex lg:flex-col lg:justify-between lg:px-12 lg:py-10 xl:px-16">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 opacity-[0.08]"
          style={{
            backgroundImage:
              'linear-gradient(to right, #94a3b8 1px, transparent 1px), linear-gradient(to bottom, #94a3b8 1px, transparent 1px)',
            backgroundSize: '56px 56px',
            maskImage: 'radial-gradient(ellipse 90% 80% at 30% 35%, black 30%, transparent 100%)',
            WebkitMaskImage: 'radial-gradient(ellipse 90% 80% at 30% 35%, black 30%, transparent 100%)',
          }}
        />

        <span className="relative text-xl font-bold tracking-tight text-white">
          Task<span className="text-indigo-400">Tracker</span>
        </span>

        <div className="relative py-10">
          <ol className="relative space-y-7">
            <span
              aria-hidden="true"
              className="absolute left-[5px] top-2 bottom-2 w-px bg-gradient-to-b from-sky-400/50 via-indigo-400/70 to-slate-700"
            />
            <li className="relative flex items-center gap-5">
              <span className="relative z-10 h-3 w-3 shrink-0 rounded-full bg-sky-400" />
              <span className="text-3xl font-semibold tracking-tight text-slate-400 xl:text-4xl">Новая</span>
            </li>
            <li className="relative flex items-center gap-5">
              <span className="relative z-10 h-3 w-3 shrink-0 rounded-full bg-amber-400 ring-4 ring-amber-400/20" />
              <span className="text-3xl font-semibold tracking-tight text-white xl:text-4xl">В работе</span>
            </li>
            <li className="relative flex items-center gap-5">
              <span className="relative z-10 h-3 w-3 shrink-0 rounded-full border-2 border-emerald-400 bg-slate-950" />
              <span className="text-3xl font-semibold tracking-tight text-slate-400 xl:text-4xl">Завершена</span>
            </li>
          </ol>

          <p className="mt-10 max-w-sm text-[15px] leading-7 text-slate-400">
            TaskTracker ведёт задачу через все этапы: от первой записи до завершения или отмены.
          </p>
        </div>

        <p className="relative max-w-xs text-sm leading-6 text-slate-500">
          Доступ только для авторизованных пользователей.
        </p>
      </aside>

      {/* ---------------------------------------------------------------- */}
      {/* Форма входа                                                       */}
      {/* ---------------------------------------------------------------- */}
      <main className="flex min-h-screen flex-col bg-white">
        <header className="px-6 pt-6 sm:px-8 lg:hidden">
          <span className="text-lg font-bold tracking-tight text-slate-900">
            Task<span className="text-indigo-600">Tracker</span>
          </span>
        </header>

        <div className="mx-auto flex w-full max-w-[420px] flex-1 flex-col justify-center px-6 py-10 sm:px-8">
          <h1 className="text-[28px] font-semibold leading-tight tracking-tight text-slate-900">
            Вход в систему
          </h1>
          <p className="mt-2 text-[15px] leading-6 text-slate-500">
            Войдите, чтобы продолжить работу с задачами.
          </p>

          <form onSubmit={handleSubmit} noValidate className="mt-8 space-y-5">
            <div>
              <label htmlFor="username" className="block text-sm font-medium text-slate-700">
                Логин
              </label>
              <input
                id="username"
                name="username"
                type="text"
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                autoFocus
                value={username}
                onChange={(e) => {
                  setUsername(e.target.value);
                  if (errors.username) setErrors((p) => ({ ...p, username: undefined }));
                }}
                disabled={pending}
                aria-invalid={!!errors.username}
                aria-describedby={errors.username ? 'username-error' : undefined}
                placeholder="Ваш логин"
                className={`${inputBase} ${
                  errors.username ? 'ring-red-400 focus:ring-red-500' : 'ring-slate-300 focus:ring-indigo-600'
                }`}
              />
              {errors.username && (
                <p id="username-error" className="mt-1.5 text-sm text-red-600">
                  {errors.username}
                </p>
              )}
            </div>

            <div>
              <label htmlFor="password" className="block text-sm font-medium text-slate-700">
                Пароль
              </label>
              <div className="relative">
                <input
                  id="password"
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => {
                    setPassword(e.target.value);
                    if (errors.password) setErrors((p) => ({ ...p, password: undefined }));
                  }}
                  disabled={pending}
                  aria-invalid={!!errors.password}
                  aria-describedby={errors.password ? 'password-error' : undefined}
                  placeholder="Ваш пароль"
                  className={`${inputBase} pr-11 ${
                    errors.password ? 'ring-red-400 focus:ring-red-500' : 'ring-slate-300 focus:ring-indigo-600'
                  }`}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  aria-label={showPassword ? 'Скрыть пароль' : 'Показать пароль'}
                  aria-pressed={showPassword}
                  aria-controls="password"
                  className="absolute inset-y-0 right-1.5 flex items-center rounded-md px-2 text-slate-500 hover:text-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-indigo-600"
                >
                  {showPassword ? <EyeOffIcon /> : <EyeIcon />}
                </button>
              </div>
              {errors.password && (
                <p id="password-error" className="mt-1.5 text-sm text-red-600">
                  {errors.password}
                </p>
              )}
            </div>

            {formError && (
              <div
                role="alert"
                className="flex items-start gap-2.5 rounded-lg border border-red-200 bg-red-50 px-3.5 py-3 text-sm leading-5 text-red-700"
              >
                <AlertIcon />
                <span>{formError}</span>
              </div>
            )}

            <Button
              type="submit"
              variant="primary"
              loading={pending}
              disabled={pending}
              aria-busy={pending}
              className="h-11 w-full font-semibold shadow-sm"
            >
              Войти
            </Button>
          </form>
        </div>

        <footer className="px-6 pb-6 text-center text-xs leading-5 text-slate-400 sm:px-8">
          Приложение рассчитано на одного пользователя. Регистрация и восстановление пароля не предусмотрены.
        </footer>
      </main>
    </div>
  );
}

function EyeIcon() {
  return (
    <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.75" aria-hidden="true">
      <path
        d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="12" cy="12" r="3" />
    </svg>
  );
}

function EyeOffIcon() {
  return (
    <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.75" aria-hidden="true">
      <path
        d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <circle cx="12" cy="12" r="3" />
      <path d="M4 4l16 16" strokeLinecap="round" />
    </svg>
  );
}

function AlertIcon() {
  return (
    <svg
      viewBox="0 0 24 24"
      className="mt-0.5 h-4 w-4 shrink-0"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      aria-hidden="true"
    >
      <circle cx="12" cy="12" r="9" />
      <path d="M12 8v5" strokeLinecap="round" />
      <circle cx="12" cy="16.5" r="0.75" fill="currentColor" stroke="none" />
    </svg>
  );
}
