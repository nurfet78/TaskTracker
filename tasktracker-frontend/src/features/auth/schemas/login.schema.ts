import { z } from 'zod';

export const loginSchema = z.object({
  username: z
    .string()
    .trim()
    .min(1, 'Введите имя пользователя')
    .max(100, 'Имя пользователя не должно превышать 100 символов'),
  password: z
    .string()
    .min(1, 'Введите пароль')
    .max(200, 'Пароль не должен превышать 200 символов'),
});

export type LoginFormValues = z.infer<typeof loginSchema>;
