import { Link, useNavigate, useParams } from 'react-router';
import { ErrorState, LoadingState } from '../components/ui/States';
import { ApiError } from '../lib/api-client';
import { errorMessage, formatDateTime } from '../lib/format';
import { PriorityBadge, StatusBadge } from '../features/tasks/components/Badges';
import { TaskActions } from '../features/tasks/components/TaskActions';
import { useTask } from '../features/tasks/hooks/useTasks';

export function TaskDetailsPage() {
  const id = Number(useParams().id);
  const navigate = useNavigate();
  const { data: task, isPending, isError, error, refetch } = useTask(id);

  const back = (
    <Link to="/tasks" className="mb-4 inline-block text-sm font-medium text-indigo-600 hover:underline">
      ← К списку задач
    </Link>
  );

  if (!Number.isInteger(id) || id <= 0) {
    return (
      <>
        {back}
        <ErrorState message="Некорректный идентификатор задачи" />
      </>
    );
  }

  if (isPending) return <LoadingState label="Загружаем задачу…" />;

  if (isError) {
    const notFound = error instanceof ApiError && error.status === 404;
    return (
      <>
        {back}
        <ErrorState
          message={notFound ? `Задача #${id} не найдена` : errorMessage(error)}
          onRetry={notFound ? undefined : () => refetch()}
        />
      </>
    );
  }

  return (
    <>
      {back}
      <article className="rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-wrap items-center gap-2">
          <StatusBadge status={task.status} />
          <PriorityBadge priority={task.priority} />
          <span className="text-xs text-slate-400">#{task.id}</span>
        </div>

        <h1 className="mt-3 break-words text-2xl font-bold tracking-tight">{task.title}</h1>

        <div className="mt-4 whitespace-pre-wrap break-words text-slate-700">
          {task.description || <span className="italic text-slate-400">Без описания</span>}
        </div>

        <dl className="mt-6 grid gap-4 border-t border-slate-100 pt-4 text-sm sm:grid-cols-3">
          <div>
            <dt className="text-slate-400">Создана</dt>
            <dd className="mt-0.5 font-medium">{formatDateTime(task.createdAt)}</dd>
          </div>
          <div>
            <dt className="text-slate-400">Обновлена</dt>
            <dd className="mt-0.5 font-medium">{formatDateTime(task.updatedAt)}</dd>
          </div>
          <div>
            <dt className="text-slate-400">Завершена</dt>
            <dd className="mt-0.5 font-medium">{formatDateTime(task.completedAt)}</dd>
          </div>
        </dl>

        <div className="mt-6 border-t border-slate-100 pt-4">
          <TaskActions task={task} onDeleted={() => navigate('/tasks', { replace: true })} />
        </div>
      </article>
    </>
  );
}
