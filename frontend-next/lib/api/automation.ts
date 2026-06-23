import { apiFetch } from './client';

export interface AutomationRequest {
  projectId: number;
  contextPackId?: number;
  startChapterNo: number;
  chapterCount: number;
  mode?: string;
}

export interface AutomationStatus {
  jobId: string;
  status: string;
  message: string;
  currentChapter?: number;
  totalChapters?: number;
  completedChapters?: number;
  failedChapter?: number;
  createdAt?: string;
  updatedAt?: string;
}

export function startAutomation(data: AutomationRequest): Promise<{ jobId: string }> {
  return apiFetch<{ jobId: string }>('/api/automation/start', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function getAutomationStatus(jobId: string): Promise<AutomationStatus> {
  return apiFetch<AutomationStatus>(`/api/automation/status/${jobId}`);
}

export function stopAutomation(jobId: string): Promise<{ stopped: boolean }> {
  return apiFetch<{ stopped: boolean }>(`/api/automation/${jobId}/stop`, {
    method: 'POST',
  });
}

export function getActiveAutomations(): Promise<AutomationStatus[]> {
  return apiFetch<AutomationStatus[]>('/api/automation/active');
}
