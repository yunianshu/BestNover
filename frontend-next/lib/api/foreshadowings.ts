import { apiFetch } from './client';
import type { Foreshadowing } from '@/lib/types';

export function listForeshadowings(projectId: number): Promise<Foreshadowing[]> {
  return apiFetch<Foreshadowing[]>(`/api/projects/${projectId}/foreshadowings`);
}

export function createForeshadowing(projectId: number, data: Partial<Foreshadowing>): Promise<Foreshadowing> {
  return apiFetch<Foreshadowing>(`/api/projects/${projectId}/foreshadowings`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updateForeshadowing(id: number, data: Partial<Foreshadowing>): Promise<Foreshadowing> {
  return apiFetch<Foreshadowing>(`/api/foreshadowings/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function deleteForeshadowing(id: number): Promise<void> {
  return apiFetch<void>(`/api/foreshadowings/${id}`, {
    method: 'DELETE',
  });
}
