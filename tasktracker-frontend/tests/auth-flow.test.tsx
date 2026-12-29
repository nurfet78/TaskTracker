import { describe, it, expect, afterEach } from 'vitest';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { renderApp } from './render';
import { createMockBackend, type MockBackend } from './mock-backend';

let backend: MockBackend;

afterEach(() => {
  backend?.restore();
});

describe('Выход и истечение сессии', () => {
  it('кнопка «Выйти» вызывает POST /api/auth/logout с CSRF-токеном и возвращает на /login', async () => {
    backend = createMockBackend({ authenticated: true });
    const { router } = renderApp(['/tasks']);

    expect(await screen.findByRole('heading', { name: 'Задачи' })).toBeInTheDocument();
    expect(screen.getByText('admin')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Выйти' }));

    expect(await screen.findByRole('heading', { name: 'Вход в систему' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');

    expect(backend.state.requests).toContain('POST /api/auth/logout');
    const logoutCall = backend.fetch.mock.calls.find(([url]) => String(url).endsWith('/api/auth/logout'));
    const init = logoutCall![1] as RequestInit;
    expect(new Headers(init.headers).get('X-XSRF-TOKEN')).toBeTruthy();
    expect(backend.state.authenticated).toBe(false);
  });

  it('после выхода данные задач недоступны (запрос не уходит)', async () => {
    backend = createMockBackend({ authenticated: true });
    renderApp(['/tasks']);

    await screen.findByRole('heading', { name: 'Задачи' });
    fireEvent.click(screen.getByRole('button', { name: 'Выйти' }));
    await screen.findByRole('heading', { name: 'Вход в систему' });

    const tasksCallsAfterLogout = backend.state.requests
      .slice(backend.state.requests.indexOf('POST /api/auth/logout'))
      .filter((r) => r.startsWith('GET /api/v1/tasks'));
    expect(tasksCallsAfterLogout).toHaveLength(0);
  });

  it('истечение сессии: 401 на защищённом запросе перенаправляет на /login', async () => {
    backend = createMockBackend({ authenticated: true });
    const { router } = renderApp(['/tasks']);

    expect(await screen.findByRole('heading', { name: 'Задачи' })).toBeInTheDocument();
    expect(await screen.findByText('Изучить Spring Security')).toBeInTheDocument();

    // Серверная сессия истекла
    backend.expireSession();

    // Переход на карточку задачи вызывает новый запрос -> 401
    fireEvent.click(screen.getByRole('link', { name: 'Подробнее' }));

    expect(await screen.findByRole('heading', { name: 'Вход в систему' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('после повторного входа открывается исходная страница', async () => {
    backend = createMockBackend({ authenticated: true });
    const { router } = renderApp(['/tasks']);

    await screen.findByText('Изучить Spring Security');
    backend.expireSession();

    fireEvent.click(screen.getByRole('link', { name: 'Подробнее' }));
    await screen.findByRole('heading', { name: 'Вход в систему' });

    fireEvent.change(screen.getByLabelText('Логин'), { target: { value: 'admin' } });
    fireEvent.change(screen.getByLabelText('Пароль'), { target: { value: 'admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    await waitFor(() => expect(router.state.location.pathname).toBe('/tasks/1'));
  });

  it('после успешного входа закешированный CSRF-токен сброшен (следующий POST получает новый)', async () => {
    backend = createMockBackend({ authenticated: false });
    renderApp(['/login']);

    await screen.findByRole('heading', { name: 'Вход в систему' });
    fireEvent.change(screen.getByLabelText('Логин'), { target: { value: 'admin' } });
    fireEvent.change(screen.getByLabelText('Пароль'), { target: { value: 'admin' } });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    await screen.findByRole('heading', { name: 'Задачи' });

    // новый запрос задач (GET) не требует CSRF; проверяем через создание задачи
    fireEvent.click(screen.getByRole('button', { name: '+ Создать задачу' }));
    const title = await screen.findByLabelText('Название *');
    fireEvent.change(title, { target: { value: 'Новая задача после входа' } });
    fireEvent.click(screen.getByRole('button', { name: 'Создать задачу' }));

    await waitFor(() => expect(backend.state.requests).toContain('POST /api/v1/tasks'));

    const postCall = backend.fetch.mock.calls.find(
      ([url, init]) => String(url).endsWith('/api/v1/tasks') && (init as RequestInit | undefined)?.method === 'POST',
    );
    const forwarded = new Headers((postCall![1] as RequestInit).headers).get('X-XSRF-TOKEN');
    // После логина сервер выдал csrf-token-2 — он и должен уйти в заголовке
    expect(forwarded).toBe('csrf-token-2');
  });
});

describe('CSRF-токен на клиенте', () => {
  it('при 403 CSRF клиент получает новый токен и повторяет POST один раз', async () => {
    backend = createMockBackend({ authenticated: true });
    renderApp(['/tasks']);

    await screen.findByRole('heading', { name: 'Задачи' });
    await screen.findByText('Изучить Spring Security');

    // Токен на сервере сменился (например, пользователь вошёл в другой вкладке)
    backend.rotateCsrf();

    fireEvent.click(screen.getByRole('button', { name: '+ Создать задачу' }));
    fireEvent.change(await screen.findByLabelText('Название *'), { target: { value: 'Задача после ротации' } });
    fireEvent.click(screen.getByRole('button', { name: 'Создать задачу' }));

    // Задача создана, хотя первый POST был отклонён
    await waitFor(() => expect(backend.state.requests.filter((r) => r === 'POST /api/v1/tasks')).toHaveLength(2));
    expect(await screen.findByText('Задача создана')).toBeInTheDocument();
  });

  it('GET-запросы не отправляют CSRF-заголовок и не требуют токена', async () => {
    backend = createMockBackend({ authenticated: true });
    renderApp(['/tasks']);

    await screen.findByText('Изучить Spring Security');

    const getCall = backend.fetch.mock.calls.find(
      ([url]) => String(url).includes('/api/v1/tasks'),
    );
    expect(new Headers((getCall![1] as RequestInit | undefined)?.headers).get('X-XSRF-TOKEN')).toBeNull();
  });
});
