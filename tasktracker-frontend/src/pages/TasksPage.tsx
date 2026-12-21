import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router';
import { Button } from '../components/ui/Button';
import { EmptyState, ErrorState, LoadingState } from '../components/ui/States';
import { errorMessage } from '../lib/format';
import { TaskCard } from '../features/tasks/components/TaskCard';
import { TaskFormDialog } from '../features/tasks/components/TaskFormDialog';
import { useTasks } from '../features/tasks/hooks/useTasks';
import {
  PRIORITY_LABELS,
  STATUS_LABELS,
  TASK_PRIORITIES,
  TASK_STATUSES,
  type TaskPriority,
  type TaskStatus,
} from '../features/tasks/types/task';

const PAGE_SIZE = 12;

function parseEnum<T extends string>(value: string | null, allowed: readonly T[]): T | undefined {
  return allowed.find((a) => a === value);
}

const selectClass =
  'rounded-lg border-0 bg-white px-3 py-2 text-sm ring-1 ring-inset ring-slate-300 focus:ring-2 focus:ring-indigo-600 focus:outline-none';

export function TasksPage() {
  const [params, setParams] = useSearchParams();
  const [creating, setCreating] = useState(false);

  const q = params.get('q') ?? '';
  const status = parseEnum<TaskStatus>(params.get('status'), TASK_STATUSES);
  const priority = parseEnum<TaskPriority>(params.get('priority'), TASK_PRIORITIES);
  const page = Math.max(0, Number(params.get('page')) || 0);

  const [search, setSearch] = useState(q);

  const update = (changes: Record<string, string | undefined>) =>
    setParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        for (const [k, v] of Object.entries(changes)) {
          if (v) next.set(k, v);
          else next.delete(k);
        }
        if (!('page' in changes)) next.delete('page');
        return next;
      },
      { replace: true },
    );

  // Поиск с задержкой, чтобы не слать запрос на каждый символ
  useEffect(() => {
    const trimmed = search.trim();
    if (trimmed === q) return;
    const t = setTimeout(() => update({ q: trimmed || undefined }), 300);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  const { data, isPending, isError, error, refetch, isFetching } = useTasks({
    q: q || undefined,
    status,
    priority,
    page,
    size: PAGE_SIZE,
  });

  const hasFilters = !!(q || status || priority);
  const reset = () => {
    setSearch('');
    setParams({}, { replace: true });
  };

  return (
    <>
      <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold tracking-tight">Задачи</h1>
        <Button variant="primary" onClick={() => setCreating(true)}>
          + Создать задачу
        </Button>
      </div>

      <div className="mb-6 flex flex-col gap-3 sm:flex-row">
        <input
          type="search"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          maxLength={200}
          placeholder="Поиск по названию…"
          aria-label="Поиск по названию"
          className={`${selectClass} flex-1`}
        />
        <select
          aria-label="Фильтр по статусу"
          value={status ?? ''}
          onChange={(e) => update({ status: e.target.value || undefined })}
          className={selectClass}
        >
          <option value="">Все статусы</option>
          {TASK_STATUSES.map((s) => (
            <option key={s} value={s}>
              {STATUS_LABELS[s]}
            </option>
          ))}
        </select>
        <select
          aria-label="Фильтр по приоритету"
          value={priority ?? ''}
          onChange={(e) => update({ priority: e.target.value || undefined })}
          className={selectClass}
        >
          <option value="">Все приоритеты</option>
          {TASK_PRIORITIES.map((p) => (
            <option key={p} value={p}>
              {PRIORITY_LABELS[p]}
            </option>
          ))}
        </select>
        {hasFilters && (
          <Button variant="ghost" onClick={reset}>
            Сбросить
          </Button>
        )}
      </div>

      {isPending ? (
        <LoadingState label="Загружаем задачи…" />
      ) : isError ? (
        <ErrorState message={errorMessage(error)} onRetry={() => refetch()} />
      ) : data.totalElements === 0 ? (
        hasFilters ? (
          <EmptyState
            title="Ничего не найдено"
            hint="Попробуйте изменить поисковый запрос или фильтры."
            action={<Button onClick={reset}>Сбросить фильтры</Button>}
          />
        ) : (
          <EmptyState
            title="Задач пока нет"
            hint="Создайте первую задачу, чтобы начать."
            action={
              <Button variant="primary" onClick={() => setCreating(true)}>
                Создать задачу
              </Button>
            }
          />
        )
      ) : (
        <>
          <p className="mb-3 text-sm text-slate-500">
            {hasFilters ? 'Найдено' : 'Всего'}: {data.totalElements}
            {isFetching && ' · обновление…'}
          </p>
          <div className="grid gap-4 md:grid-cols-2">
            {data.content.map((t) => (
              <TaskCard key={t.id} task={t} />
            ))}
          </div>

          {data.totalPages > 1 && (
            <nav className="mt-6 flex items-center justify-center gap-4" aria-label="Страницы">
              <Button disabled={page === 0} onClick={() => update({ page: page > 1 ? String(page - 1) : undefined })}>
                ← Назад
              </Button>
              <span className="text-sm text-slate-600">
                Страница {data.page + 1} из {data.totalPages}
              </span>
              <Button disabled={data.last} onClick={() => update({ page: String(page + 1) })}>
                Вперёд →
              </Button>
            </nav>
          )}
        </>
      )}

      {creating && <TaskFormDialog onClose={() => setCreating(false)} />}
    </>
  );
}
