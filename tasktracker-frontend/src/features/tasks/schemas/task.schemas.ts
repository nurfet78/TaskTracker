import { z } from 'zod';
import { TASK_PRIORITIES } from '../types/task';

export const taskFormSchema = z.object({
  title: z
    .string()
    .trim()
    .min(1, 'Укажите название задачи')
    .max(200, 'Название задачи не должно превышать 200 символов'),
  description: z.string().max(2000, 'Описание не должно превышать 2000 символов'),
  priority: z.enum(TASK_PRIORITIES, { message: 'Выберите приоритет' }),
});

export type TaskFormValues = z.infer<typeof taskFormSchema>;
