import { apiFetch } from './client';
import type { Task } from '@/lib/types';

export function listTasks(projectId: number): Promise<Task[]> {
  return apiFetch<Task[]>(`/api/projects/${projectId}/tasks`);
}

export function createTask(projectId: number, data: Partial<Task>): Promise<Task> {
  return apiFetch<Task>(`/api/projects/${projectId}/tasks`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function getTask(id: number): Promise<Task> {
  return apiFetch<Task>(`/api/tasks/${id}`);
}

export function updateTask(id: number, data: Partial<Task>): Promise<Task> {
  return apiFetch<Task>(`/api/tasks/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function deleteTask(id: number): Promise<void> {
  return apiFetch<void>(`/api/tasks/${id}`, {
    method: 'DELETE',
  });
}

export function completeTask(id: number): Promise<Task> {
  return apiFetch<Task>(`/api/tasks/${id}/complete`, {
    method: 'POST',
  });
}
