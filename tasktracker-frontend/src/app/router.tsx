import { createBrowserRouter, Navigate, type RouteObject } from 'react-router';
import { Layout } from '../components/layout/Layout';
import { TasksPage } from '../pages/TasksPage';
import { TaskDetailsPage } from '../pages/TaskDetailsPage';
import { LoginPage } from '../pages/LoginPage';
import { RequireAuth } from '../features/auth/components/RequireAuth';

export const routes: RouteObject[] = [
  { path: '/login', element: <LoginPage /> },
  {
    element: (
      <RequireAuth>
        <Layout />
      </RequireAuth>
    ),
    children: [
      { path: '/', element: <Navigate to="/tasks" replace /> },
      { path: '/tasks', element: <TasksPage /> },
      { path: '/tasks/:id', element: <TaskDetailsPage /> },
      { path: '*', element: <Navigate to="/tasks" replace /> },
    ],
  },
];

export const router = createBrowserRouter(routes);
