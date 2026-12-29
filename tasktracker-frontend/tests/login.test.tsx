import { describe, it, expect, afterEach } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderApp } from './render';
import { createMockBackend, type MockBackend } from './mock-backend';

let backend: MockBackend;

afterEach(() => {
  backend?.restore();
});

describe('LoginPage и защита маршрутов', () => {
  it('неавторизованного пользователя перенаправляет на /login и показывает форму входа', async () => {
    backend = createMockBackend({ authenticated: false });
    const { router } = renderApp(['/tasks']);

    expect(await screen.findByRole('heading', { name: 'Вход в систему' })).toBeInTheDocument();
    expect(screen.getByLabelText('Логин')).toBeInTheDocument();
    expect(screen.getByLabelText('Пароль')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Войти' })).toBeInTheDocument();

    expect(router.state.location.pathname).toBe('/login');

    // /api/auth/me вызывается один раз при загрузке — без циклов редиректа
    const meCalls = backend.state.requests.filter((r) => r === 'GET /api/auth/me');
    expect(meCalls).toHaveLength(1);
  });

  it('неавторизованному при прямом открытии /tasks/:id тоже показывается вход', async () => {
    backend = createMockBackend({ authenticated: false });
    const { router } = renderApp(['/tasks/1']);

    expect(await screen.findByRole('heading', { name: 'Вход в систему' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('неавторизованный запрос к API задач не отправляется', async () => {
    backend = createMockBackend({ authenticated: false });
    renderApp(['/tasks']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    expect(backend.state.requests.some((r) => r.startsWith('GET /api/v1/tasks'))).toBe(false);
  });

  it('авторизованный пользователь при открытии /login перенаправляется в /tasks', async () => {
    backend = createMockBackend({ authenticated: true });
    const { router } = renderApp(['/login']);

    expect(await screen.findByRole('heading', { name: 'Задачи' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/tasks');
    expect(await screen.findByText('Изучить Spring Security')).toBeInTheDocument();
  });

  it('успешный вход: отправляет /api/auth/login с CSRF-заголовком и перенаправляет на /tasks', async () => {
    backend = createMockBackend({ authenticated: false });
    const { router } = renderApp(['/tasks']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    fireEvent.change(screen.getByLabelText('Логин'), { target: { value: 'admin' } });
    fireEvent.change(screen.getByLabelText('Пароль'), { target: { value: 'admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    expect(await screen.findByRole('heading', { name: 'Задачи' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/tasks');
    expect(await screen.findByText('Изучить Spring Security')).toBeInTheDocument();

    // CSRF-токен запрошен до входа, сам вход выполнен с заголовком X-XSRF-TOKEN
    expect(backend.state.requests).toContain('GET /api/auth/csrf');
    expect(backend.state.requests).toContain('POST /api/auth/login');

    const loginCall = backend.fetch.mock.calls.find(([url]) => String(url).endsWith('/api/auth/login'));
    expect(loginCall).toBeDefined();
    const loginInit = loginCall![1] as RequestInit;
    expect(new Headers(loginInit.headers).get('X-XSRF-TOKEN')).toBe('csrf-token-1');
    expect(loginInit.credentials).toBe('same-origin');

    // после входа список задач загружен с новой (уже авторизованной) сессией
    expect(backend.state.requests).toContain('GET /api/v1/tasks');
  });

  it('возвращает пользователя на исходную защищённую страницу после входа', async () => {
    backend = createMockBackend({ authenticated: false });
    const { router } = renderApp(['/tasks/1']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    fireEvent.change(screen.getByLabelText('Логин'), { target: { value: 'admin' } });
    fireEvent.change(screen.getByLabelText('Пароль'), { target: { value: 'admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    await waitFor(() => expect(router.state.location.pathname).toBe('/tasks/1'));
  });

  it('неверный пароль: показывает сообщение об ошибке и остаётся на странице входа', async () => {
    backend = createMockBackend({ authenticated: false });
    const { router } = renderApp(['/login']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    fireEvent.change(screen.getByLabelText('Логин'), { target: { value: 'admin' } });
    fireEvent.change(screen.getByLabelText('Пароль'), { target: { value: 'wrong-password' } });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Неверное имя пользователя или пароль');
    expect(router.state.location.pathname).toBe('/login');
    expect(screen.getByRole('button', { name: 'Войти' })).toBeEnabled();
  });

  it('неверный логин: показывает то же сообщение об ошибке', async () => {
    backend = createMockBackend({ authenticated: false });
    renderApp(['/login']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    fireEvent.change(screen.getByLabelText('Логин'), { target: { value: 'nobody' } });
    fireEvent.change(screen.getByLabelText('Пароль'), { target: { value: 'admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Неверное имя пользователя или пароль');
  });

  it('сетевая ошибка: показывает понятное сообщение', async () => {
    backend = createMockBackend({ authenticated: false });
    renderApp(['/login']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    // Обрываем сеть только для /api/auth/login
    const original = backend.fetch.getMockImplementation()!;
    backend.fetch.mockImplementation(async (input: RequestInfo | URL, init?: RequestInit) => {
      if (String(input).endsWith('/api/auth/login')) throw new TypeError('Failed to fetch');
      return original(input, init);
    });

    fireEvent.change(screen.getByLabelText('Логин'), { target: { value: 'admin' } });
    fireEvent.change(screen.getByLabelText('Пароль'), { target: { value: 'admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Не удалось связаться с сервером');
  });

  it('валидация: пустые поля не отправляют запрос', async () => {
    backend = createMockBackend({ authenticated: false });
    renderApp(['/login']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    expect(await screen.findByText('Введите имя пользователя')).toBeInTheDocument();
    expect(screen.getByText('Введите пароль')).toBeInTheDocument();
    expect(backend.state.requests).not.toContain('POST /api/auth/login');
  });

  it('кнопка показать/скрыть переключает тип поля пароля', async () => {
    backend = createMockBackend({ authenticated: false });
    renderApp(['/login']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    const password = screen.getByLabelText('Пароль');
    expect(password).toHaveAttribute('type', 'password');

    fireEvent.click(screen.getByRole('button', { name: 'Показать пароль' }));
    expect(password).toHaveAttribute('type', 'text');

    fireEvent.click(screen.getByRole('button', { name: 'Скрыть пароль' }));
    expect(password).toHaveAttribute('type', 'password');
  });

  it('во время запроса кнопка блокируется и показывает индикатор загрузки', async () => {
    backend = createMockBackend({ authenticated: false });
    renderApp(['/login']);

    await screen.findByRole('heading', { name: 'Вход в систему' });

    let releaseLogin: () => void = () => {};
    const gate = new Promise<void>((resolve) => {
      releaseLogin = resolve;
    });
    const original = backend.fetch.getMockImplementation()!;
    backend.fetch.mockImplementation(async (input: RequestInfo | URL, init?: RequestInit) => {
      if (String(input).endsWith('/api/auth/login')) await gate;
      return original(input, init);
    });

    fireEvent.change(screen.getByLabelText('Логин'), { target: { value: 'admin' } });
    fireEvent.change(screen.getByLabelText('Пароль'), { target: { value: 'admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    const submit = screen.getByRole('button', { name: 'Войти' });
    await waitFor(() => expect(submit).toBeDisabled());
    expect(submit).toHaveAttribute('aria-busy', 'true');

    // повторное нажатие не отправляет второй запрос
    fireEvent.click(submit);
    fireEvent.submit(submit.closest('form')!);
    const loginCalls = backend.fetch.mock.calls.filter(([url]) => String(url).endsWith('/api/auth/login'));
    expect(loginCalls).toHaveLength(1);

    releaseLogin();
    expect(await screen.findByRole('heading', { name: 'Задачи' })).toBeInTheDocument();
  });
});
