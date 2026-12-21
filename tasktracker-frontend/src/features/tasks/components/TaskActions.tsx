import { useState } from 'react';
import { Button } from '../../../components/ui/Button';
import { Modal } from '../../../components/ui/Modal';
import { useToast } from '../../../components/ui/Toast';
import { errorMessage } from '../../../lib/format';
import { useChangeStatus, useDeleteTask } from '../hooks/useTasks';
import {
  canTransition,
  isDeletable,
  isEditable,
  type Task,
  type TaskStatus,
} from '../types/task';
import { TaskFormDialog } from './TaskFormDialog';

type Dialog = 'complete' | 'cancel' | 'edit' | 'delete' | null;

interface Props {
  task: Task;
  onDeleted?: () => void;
}

const statusDialogText = {
  complete: {
    title: 'Завершить задачу?',
    confirm: 'Завершить',
    target: 'DONE' as TaskStatus,
    success: 'Задача завершена',
    variant: 'primary' as const,
  },
  cancel: {
    title: 'Отменить задачу?',
    confirm: 'Отменить задачу',
    target: 'CANCELLED' as TaskStatus,
    success: 'Задача отменена',
    variant: 'danger' as const,
  },
};

/** Кнопки действий, зависящие от статуса задачи, и связанные с ними диалоги. */
export function TaskActions({ task, onDeleted }: Props) {
  const toast = useToast();
  const [dialog, setDialog] = useState<Dialog>(null);
  const changeStatus = useChangeStatus();
  const remove = useDeleteTask();
  const close = () => setDialog(null);

  async function start() {
    try {
      await changeStatus.mutateAsync({ id: task.id, newStatus: 'IN_PROGRESS' });
      toast.success('Задача взята в работу');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  }

  return (
    <>
      <div className="flex flex-wrap gap-2">
        {canTransition(task.status, 'IN_PROGRESS') && (
          <Button size="sm" variant="primary" onClick={start} loading={changeStatus.isPending}>
            Начать
          </Button>
        )}
        {canTransition(task.status, 'DONE') && (
          <Button size="sm" variant="primary" onClick={() => setDialog('complete')}>
            Завершить
          </Button>
        )}
        {canTransition(task.status, 'CANCELLED') && (
          <Button size="sm" onClick={() => setDialog('cancel')}>
            Отменить
          </Button>
        )}
        {isEditable(task.status) && (
          <Button size="sm" onClick={() => setDialog('edit')}>
            Редактировать
          </Button>
        )}
        {isDeletable(task.status) && (
          <Button size="sm" variant="ghost" className="text-red-600 hover:bg-red-50" onClick={() => setDialog('delete')}>
            Удалить
          </Button>
        )}
      </div>

      {(dialog === 'complete' || dialog === 'cancel') && (
        <StatusDialog
          key={dialog}
          {...statusDialogText[dialog]}
          pending={changeStatus.isPending}
          onClose={close}
          onConfirm={async () => {
            try {
              await changeStatus.mutateAsync({
                id: task.id,
                newStatus: statusDialogText[dialog].target,
              });
              toast.success(statusDialogText[dialog].success);
              close();
            } catch (e) {
              toast.error(errorMessage(e));
              close();
            }
          }}
        />
      )}

      {dialog === 'edit' && <TaskFormDialog task={task} onClose={close} />}

      {dialog === 'delete' && (
        <Modal title="Удалить задачу?" onClose={close}>
          <p className="text-sm text-slate-600">
            Задача «{task.title}» будет удалена без возможности восстановления.
          </p>
          <div className="mt-6 flex justify-end gap-2">
            <Button onClick={close} disabled={remove.isPending}>
              Отмена
            </Button>
            <Button
              variant="danger"
              loading={remove.isPending}
              onClick={async () => {
                try {
                  await remove.mutateAsync(task.id);
                  toast.success('Задача удалена');
                  close();
                  onDeleted?.();
                } catch (e) {
                  toast.error(errorMessage(e));
                  close();
                }
              }}
            >
              Удалить
            </Button>
          </div>
        </Modal>
      )}
    </>
  );
}

function StatusDialog({
  title,
  confirm,
  variant,
  pending,
  onClose,
  onConfirm,
}: {
  title: string;
  confirm: string;
  variant: 'primary' | 'danger';
  pending: boolean;
  onClose: () => void;
  onConfirm: () => void;
}) {
  return (
    <Modal title={title} onClose={onClose}>
      <p className="text-sm text-slate-600">Это действие нельзя будет отменить.</p>
      <div className="mt-6 flex justify-end gap-2">
        <Button onClick={onClose} disabled={pending}>
          Назад
        </Button>
        <Button variant={variant} loading={pending} onClick={onConfirm}>
          {confirm}
        </Button>
      </div>
    </Modal>
  );
}
