import { apiFetch } from './client';
import type { Chapter, ChapterVersion } from '@/lib/types';

export function listChapters(projectId: number): Promise<Chapter[]> {
  return apiFetch<Chapter[]>(`/api/projects/${projectId}/chapters`);
}

export function createChapter(projectId: number, data: Partial<Chapter>): Promise<Chapter> {
  return apiFetch<Chapter>(`/api/projects/${projectId}/chapters`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function getChapter(id: number): Promise<Chapter> {
  return apiFetch<Chapter>(`/api/chapters/${id}`);
}

export function updateChapter(id: number, data: Partial<Chapter>): Promise<Chapter> {
  return apiFetch<Chapter>(`/api/chapters/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function deleteChapter(id: number): Promise<void> {
  return apiFetch<void>(`/api/chapters/${id}`, {
    method: 'DELETE',
  });
}

export function listChapterVersions(chapterId: number): Promise<ChapterVersion[]> {
  return apiFetch<ChapterVersion[]>(`/api/chapters/${chapterId}/versions`);
}

export function createChapterVersion(
  chapterId: number,
  data: Partial<ChapterVersion>
): Promise<ChapterVersion> {
  return apiFetch<ChapterVersion>(`/api/chapters/${chapterId}/versions`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}
