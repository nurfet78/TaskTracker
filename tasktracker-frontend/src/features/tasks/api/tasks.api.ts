import { apiRequest } from '../../../lib/api-client';
import type {
  ChangeStatusRequest,
  CreateTaskRequest,
  PageResponse,
  Task,
  TaskListParams,
  UpdateTaskRequest,
} from '../types/task';

const BASE = '/api/v1/tasks';

export const tasksApi = {
  list: (params: TaskListParams, signal?: AbortSignal) =>
    apiRequest<PageResponse<Task>>(BASE, { params: { ...params }, signal }),

  get: (id: number, signal?: AbortSignal) => apiRequest<Task>(`${BASE}/${id}`, { signal }),

  create: (body: CreateTaskRequest) => apiRequest<Task>(BASE, { method: 'POST', body }),

  update: (id: number, body: UpdateTaskRequest) =>
    apiRequest<Task>(`${BASE}/${id}`, { method: 'PUT', body }),

  changeStatus: (id: number, body: ChangeStatusRequest) =>
    apiRequest<Task>(`${BASE}/${id}/status`, { method: 'PATCH', body }),

  remove: (id: number) => apiRequest<void>(`${BASE}/${id}`, { method: 'DELETE' }),
};
