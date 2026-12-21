import { Modal } from '../../../components/ui/Modal';
import { useToast } from '../../../components/ui/Toast';
import { useCreateTask, useUpdateTask } from '../hooks/useTasks';
import type { TaskFormValues } from '../schemas/task.schemas';
import type { Task } from '../types/task';
import { TaskForm } from './TaskForm';

interface Props {
  /** Если передана задача — режим редактирования, иначе создание */
  task?: Task;
  onClose: () => void;
}

export function TaskFormDialog({ task, onClose }: Props) {
  const toast = useToast();
  const create = useCreateTask();
  const update = useUpdateTask();

  async function handleSubmit(values: TaskFormValues) {
    const body = {
      title: values.title,
      description: values.description.trim() || null,
      priority: values.priority,
    };

    if (task) {
      await update.mutateAsync({ id: task.id, body });
      toast.success('Задача обновлена');
    } else {
      await create.mutateAsync(body);
      toast.success('Задача создана');
    }
    onClose();
  }

  return (
    <Modal title={task ? 'Редактирование задачи' : 'Новая задача'} onClose={onClose}>
      <TaskForm
        initial={task}
        submitLabel={task ? 'Сохранить' : 'Создать задачу'}
        onSubmit={handleSubmit}
        onCancel={onClose}
      />
    </Modal>
  );
}
