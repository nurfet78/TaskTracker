# TaskTracker Frontend

React 19 + TypeScript + Vite + Tailwind CSS 4 + TanStack Query + React Router 7 + Zod.

## Запуск

```bash
npm install
npm run dev        # http://localhost:5173, запросы /api проксируются на http://localhost:8888
npm run build      # проверка типов + production-сборка в dist/
```

Адрес backend для proxy: `VITE_BACKEND_URL` (см. `.env.example`).

## Контракт API (из backend)

- `GET /api/v1/tasks?status&priority&q&page&size` → `PageResponse<TaskResponse>`
- `GET|PUT|DELETE /api/v1/tasks/{id}`, `POST /api/v1/tasks`
- `PATCH /api/v1/tasks/{id}/status` с телом `{ newStatus }`
- Ошибки — `ProblemDetail` с `detail` и `fieldErrors[]`
