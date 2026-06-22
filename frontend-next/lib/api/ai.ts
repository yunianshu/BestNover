import { apiFetch } from './client';
import type {
  ContextPack,
  ChapterCommit,
  QualityReview,
  AiFlavorReview,
} from '@/lib/types';

export interface CreateContextPackRequest {
  taskId: number;
  chapterNo: number;
}

export interface CreateContextPackResponse {
  contextPackId: number;
  tokenEstimate: number;
  status: string;
}

export function listContextPacks(projectId: number): Promise<ContextPack[]> {
  return apiFetch<ContextPack[]>(`/api/projects/${projectId}/context-packs`);
}

export function createContextPack(
  projectId: number,
  data: CreateContextPackRequest
): Promise<CreateContextPackResponse> {
  return apiFetch<CreateContextPackResponse>(
    `/api/projects/${projectId}/context-packs`,
    {
      method: 'POST',
      body: JSON.stringify(data),
    }
  );
}

export function getContextPack(id: number): Promise<ContextPack> {
  return apiFetch<ContextPack>(`/api/context-packs/${id}`);
}

export function previewContextPack(id: number): Promise<{ content: string }> {
  return apiFetch<{ content: string }>(`/api/context-packs/${id}/preview`, {
    method: 'POST',
  });
}

export interface WriteChapterRequest {
  contextPackId: number;
  chapterNo: number;
  mode?: string;
}

export interface WriteChapterResponse {
  chapterId: number;
  versionId: number;
  status: string;
  jobId?: string;
}

export function writeChapter(
  projectId: number,
  data: WriteChapterRequest
): Promise<WriteChapterResponse> {
  return apiFetch<WriteChapterResponse>(
    `/api/projects/${projectId}/ai/write-chapter`,
    {
      method: 'POST',
      body: JSON.stringify(data),
    }
  );
}

export interface ExtractCommitRequest {
  chapterId: number;
  versionId: number;
}

export interface ExtractCommitResponse {
  commitId: number;
  status: string;
}

export function extractCommit(
  projectId: number,
  data: ExtractCommitRequest
): Promise<ExtractCommitResponse> {
  return apiFetch<ExtractCommitResponse>(
    `/api/projects/${projectId}/ai/extract-commit`,
    {
      method: 'POST',
      body: JSON.stringify(data),
    }
  );
}

export interface ApplyCommitRequest {
  commitId: number;
}

export interface ApplyCommitResponse {
  status: string;
  updated: {
    characterStates: number;
    foreshadowings: number;
    tasks: number;
    summaries: number;
  };
}

export function applyCommit(
  projectId: number,
  data: ApplyCommitRequest
): Promise<ApplyCommitResponse> {
  return apiFetch<ApplyCommitResponse>(
    `/api/projects/${projectId}/ai/apply-commit`,
    {
      method: 'POST',
      body: JSON.stringify(data),
    }
  );
}

export function getCommit(commitId: number): Promise<ChapterCommit> {
  return apiFetch<ChapterCommit>(`/api/chapter-commits/${commitId}`);
}

export interface ReviewRequest {
  versionId: number;
  reviewMode?: string;
}

export interface QualityReviewResponse {
  reviewId: number;
  score: number;
  issueCount: number;
}

export function createQualityReview(
  chapterId: number,
  data: ReviewRequest
): Promise<QualityReviewResponse> {
  return apiFetch<QualityReviewResponse>(
    `/api/chapters/${chapterId}/quality/review`,
    {
      method: 'POST',
      body: JSON.stringify(data),
    }
  );
}

export function listQualityReviews(chapterId: number): Promise<QualityReview[]> {
  return apiFetch<QualityReview[]>(`/api/chapters/${chapterId}/quality/reviews`);
}

export interface DeAiReviewResponse {
  reviewId: number;
  aiFlavorScore: number;
  issueCount: number;
}

export function createDeAiReview(
  chapterId: number,
  data: ReviewRequest
): Promise<DeAiReviewResponse> {
  return apiFetch<DeAiReviewResponse>(
    `/api/chapters/${chapterId}/deai/review`,
    {
      method: 'POST',
      body: JSON.stringify(data),
    }
  );
}

export function listDeAiReviews(chapterId: number): Promise<AiFlavorReview[]> {
  return apiFetch<AiFlavorReview[]>(`/api/chapters/${chapterId}/deai/reviews`);
}
