import { apiFetch } from './client';
import type { BibleEntry } from '@/lib/types';

export function listBible(projectId: number): Promise<BibleEntry[]> {
  return apiFetch<BibleEntry[]>(`/api/projects/${projectId}/bible`);
}

export function createBibleEntry(projectId: number, data: Partial<BibleEntry>): Promise<BibleEntry> {
  return apiFetch<BibleEntry>(`/api/projects/${projectId}/bible`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updateBibleEntry(id: number, data: Partial<BibleEntry>): Promise<BibleEntry> {
  return apiFetch<BibleEntry>(`/api/bible/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}
