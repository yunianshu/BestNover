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

export interface OutlineDetail {
  id: number;
  chapterNo: number;
  title: string;
  summary: string;
  storyBeat: string;
  overallScore: number;
  status: string;
  location?: string;
  mood?: string;
  powerProgression?: string;
  foreshadowingField?: string;
  chapterHook?: string;
  emotionalArc?: string;
  chapterGoal?: string;
  payoffDesign?: string;
  keyEvents?: string;
  charactersInvolved?: string;
  tensionPoints?: string;
}

export function listOutlines(projectId: number): Promise<OutlineDetail[]> {
  return apiFetch<OutlineDetail[]>(`/api/projects/${projectId}/outlines`);
}

