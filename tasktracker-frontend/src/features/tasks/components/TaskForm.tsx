import { useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { ApiError } from '../../../lib/api-client';
import { errorMessage } from '../../../lib/format';
import { taskFormSchema, type TaskFormValues } from '../schemas/task.schemas';
import { PRIORITY_LABELS, TASK_PRIORITIES, type Task } from '../types/task';

interface TaskFormProps {
  initial?: Task;
  submitLabel: string;
  onSubmit: (values: TaskFormValues) => Promise<void>;
  onCancel: () => void;
}

type Errors = Partial<Record<keyof TaskFormValues, string>>;

const inputClass =
  'mt-1 block w-full rounded-lg border-0 px-3 py-2 text-sm text-slate-900 ring-1 ring-inset ring-slate-300 placeholder:text-slate-400 focus:ring-2 focus:ring-indigo-600 focus:outline-none';

export function TaskForm({ initial, submitLabel, onSubmit, onCancel }: TaskFormProps) {
  const [values, setValues] = useState<TaskFormValues>({
    title: initial?.title ?? '',
    description: initial?.description ?? '',
    priority: initial?.priority ?? 'MEDIUM',
  });
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  const set = <K extends keyof TaskFormValues>(key: K, value: TaskFormValues[K]) =>
    setValues((v) => ({ ...v, [key]: value }));

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);

    const parsed = taskFormSchema.safeParse(values);
    if (!parsed.success) {
      const next: Errors = {};
      for (const issue of parsed.error.issues) {
        const key = issue.path[0] as keyof TaskFormValues;
        next[key] ??= issue.message;
      }
      setErrors(next);
      return;
    }
    setErrors({});

    setPending(true);
    try {
      await onSubmit(parsed.data);
    } catch (err) {
      // Ошибки валидации с backend раскладываем по полям
      if (err instanceof ApiError && err.fieldErrors.length > 0) {
        const next: Errors = {};
        for (const fe of err.fieldErrors) next[fe.field as keyof TaskFormValues] = fe.message;
        setErrors(next);
      } else {
        setFormError(errorMessage(err));
      }
    } finally {
      setPending(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      <div>
        <label htmlFor="title" className="block text-sm font-medium text-slate-700">
          Название *
        </label>
        <input
          id="title"
          autoFocus
          className={inputClass}
          value={values.title}
          onChange={(e) => set('title', e.target.value)}
          aria-invalid={!!errors.title}
          placeholder="Что нужно сделать?"
        />
        {errors.title && <p className="mt-1 text-sm text-red-600">{errors.title}</p>}
      </div>

      <div>
        <label htmlFor="description" className="block text-sm font-medium text-slate-700">
          Описание
        </label>
        <textarea
          id="description"
          rows={4}
          className={inputClass}
          value={values.description}
          onChange={(e) => set('description', e.target.value)}
          aria-invalid={!!errors.description}
        />
        {errors.description && <p className="mt-1 text-sm text-red-600">{errors.description}</p>}
      </div>

      <div>
        <label htmlFor="priority" className="block text-sm font-medium text-slate-700">
          Приоритет
        </label>
        <select
          id="priority"
          className={inputClass}
          value={values.priority}
          onChange={(e) => set('priority', e.target.value as TaskFormValues['priority'])}
        >
          {TASK_PRIORITIES.map((p) => (
            <option key={p} value={p}>
              {PRIORITY_LABELS[p]}
            </option>
          ))}
        </select>
        {errors.priority && <p className="mt-1 text-sm text-red-600">{errors.priority}</p>}
      </div>

      {formError && (
        <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700" role="alert">
          {formError}
        </p>
      )}

      <div className="flex justify-end gap-2 pt-2">
        <Button variant="secondary" onClick={onCancel} disabled={pending}>
          Отмена
        </Button>
        <Button variant="primary" type="submit" loading={pending}>
          {submitLabel}
        </Button>
      </div>
    </form>
  );
}
