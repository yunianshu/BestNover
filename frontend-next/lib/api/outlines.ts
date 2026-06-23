import { apiFetch } from './client';

export interface OutlineGenerateResponse {
  status: string;
  outlineId?: number;
  chapterNo?: number;
  title?: string;
  summary?: string;
  score?: number;
  message?: string;
}

export function generateOutline(projectId: number, chapterNo: number, premise: string): Promise<OutlineGenerateResponse> {
  return apiFetch<OutlineGenerateResponse>(`/api/projects/${projectId}/outlines/generate`, {
    method: 'POST',
    body: JSON.stringify({ chapterNo, premise }),
  });
}
