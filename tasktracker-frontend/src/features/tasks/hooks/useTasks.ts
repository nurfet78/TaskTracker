import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { tasksApi } from '../api/tasks.api';
import type {
  ChangeStatusRequest,
  CreateTaskRequest,
  TaskListParams,
  UpdateTaskRequest,
} from '../types/task';

export const taskKeys = {
  lists: () => ['tasks', 'list'] as const,
  list: (params: TaskListParams) => ['tasks', 'list', params] as const,
  detail: (id: number) => ['tasks', 'detail', id] as const,
};

export function useTasks(params: TaskListParams) {
  return useQuery({
    queryKey: taskKeys.list(params),
    queryFn: ({ signal }) => tasksApi.list(params, signal),
    placeholderData: keepPreviousData,
  });
}

export function useTask(id: number) {
  return useQuery({
    queryKey: taskKeys.detail(id),
    queryFn: ({ signal }) => tasksApi.get(id, signal),
    enabled: Number.isInteger(id) && id > 0,
  });
}

export function useCreateTask() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateTaskRequest) => tasksApi.create(body),
    onSuccess: () => qc.invalidateQueries({ queryKey: taskKeys.lists() }),
  });
}

export function useUpdateTask() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, body }: { id: number; body: UpdateTaskRequest }) => tasksApi.update(id, body),
    onSuccess: (task) => {
      qc.setQueryData(taskKeys.detail(task.id), task);
      return qc.invalidateQueries({ queryKey: taskKeys.lists() });
    },
  });
}

export function useChangeStatus() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, ...body }: { id: number } & ChangeStatusRequest) =>
      tasksApi.changeStatus(id, body),
    onSuccess: (task) => {
      qc.setQueryData(taskKeys.detail(task.id), task);
      return qc.invalidateQueries({ queryKey: taskKeys.lists() });
    },
    // При конфликте (например, статус изменили в другом месте) подтягиваем актуальные данные
    onError: () => qc.invalidateQueries({ queryKey: ['tasks'] }),
  });
}

export function useDeleteTask() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => tasksApi.remove(id),
    onSuccess: (_, id) => {
      qc.removeQueries({ queryKey: taskKeys.detail(id) });
      return qc.invalidateQueries({ queryKey: taskKeys.lists() });
    },
    onError: () => qc.invalidateQueries({ queryKey: ['tasks'] }),
  });
}
