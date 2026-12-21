import { Link } from 'react-router';
import { formatDateTime } from '../../../lib/format';
import type { Task } from '../types/task';
import { PriorityBadge, StatusBadge } from './Badges';
import { TaskActions } from './TaskActions';

export function TaskCard({ task }: { task: Task }) {
  return (
    <article className="flex flex-col gap-3 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex flex-wrap items-center gap-2">
        <StatusBadge status={task.status} />
        <PriorityBadge priority={task.priority} />
      </div>

      <div className="min-w-0 flex-1">
        <h3 className="break-words text-base font-semibold text-slate-900">
          <Link to={`/tasks/${task.id}`} className="hover:text-indigo-600">
            {task.title}
          </Link>
        </h3>
        {task.description ? (
          <p className="mt-1 line-clamp-3 break-words text-sm text-slate-600">{task.description}</p>
        ) : (
          <p className="mt-1 text-sm italic text-slate-400">Без описания</p>
        )}
      </div>

      <p className="text-xs text-slate-400">Создана: {formatDateTime(task.createdAt)}</p>

      <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-3">
        <TaskActions task={task} />
        <Link to={`/tasks/${task.id}`} className="text-sm font-medium text-indigo-600 hover:underline">
          Подробнее
        </Link>
      </div>
    </article>
  );
}
