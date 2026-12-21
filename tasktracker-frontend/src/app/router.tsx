import { createBrowserRouter, Navigate } from 'react-router';
import { Layout } from '../components/layout/Layout';
import { TasksPage } from '../pages/TasksPage';
import { TaskDetailsPage } from '../pages/TaskDetailsPage';

export const router = createBrowserRouter([
  {
    element: <Layout />,
    children: [
      { path: '/', element: <Navigate to="/tasks" replace /> },
      { path: '/tasks', element: <TasksPage /> },
      { path: '/tasks/:id', element: <TaskDetailsPage /> },
      { path: '*', element: <Navigate to="/tasks" replace /> },
    ],
  },
]);
