// Типы соответствуют backend DTO: TaskResponse, CreateTaskRequest, UpdateTaskRequest,
// ChangeStatusRequest, PageResponse, enum TaskStatus / TaskPriority.

export const TASK_STATUSES = ['NEW', 'IN_PROGRESS', 'DONE', 'CANCELLED'] as const;
export type TaskStatus = (typeof TASK_STATUSES)[number];

export const TASK_PRIORITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const;
export type TaskPriority = (typeof TASK_PRIORITIES)[number];

export interface Task {
  id: number;
  title: string;
  description: string | null;
  status: TaskStatus;
  priority: TaskPriority;
  createdAt: string;
  updatedAt: string;
  completedAt: string | null;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface CreateTaskRequest {
  title: string;
  description?: string | null;
  priority: TaskPriority;
}

export type UpdateTaskRequest = CreateTaskRequest;

export interface ChangeStatusRequest {
  newStatus: TaskStatus;
}

export interface TaskListParams {
  status?: TaskStatus;
  priority?: TaskPriority;
  q?: string;
  page?: number;
  size?: number;
}

export const STATUS_LABELS: Record<TaskStatus, string> = {
  NEW: 'Новая',
  IN_PROGRESS: 'В работе',
  DONE: 'Завершена',
  CANCELLED: 'Отменена',
};

export const PRIORITY_LABELS: Record<TaskPriority, string> = {
  LOW: 'Низкий',
  MEDIUM: 'Средний',
  HIGH: 'Высокий',
  CRITICAL: 'Критический',
};

// Зеркало TaskStatus.canTransitionTo / isDeletable на backend (backend остаётся источником правды).
export const ALLOWED_TRANSITIONS: Record<TaskStatus, TaskStatus[]> = {
  NEW: ['IN_PROGRESS', 'CANCELLED'],
  IN_PROGRESS: ['DONE', 'CANCELLED'],
  DONE: [],
  CANCELLED: [],
};

export const canTransition = (from: TaskStatus, to: TaskStatus) =>
  ALLOWED_TRANSITIONS[from].includes(to);

export const isEditable = (s: TaskStatus) => s === 'NEW' || s === 'IN_PROGRESS';
export const isDeletable = (s: TaskStatus) => s !== 'IN_PROGRESS';
