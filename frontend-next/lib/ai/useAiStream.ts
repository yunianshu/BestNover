'use client';

import { useCallback, useRef, useState } from 'react';
import type { StreamEvent } from '@/lib/types';

export interface AiStreamStep {
  id: string;
  type: StreamEvent['type'];
  status?: string;
  message?: string;
  target?: string;
  content?: string;
  createdAt: number;
}

export interface UseAiStreamResult {
  steps: AiStreamStep[];
  outputs: Record<string, string>;
  status: 'idle' | 'connecting' | 'streaming' | 'done' | 'error';
  error: string | null;
  startStream: (jobId: string) => void;
  stopStream: () => void;
  clear: () => void;
  addStep: (step: Omit<AiStreamStep, 'id' | 'createdAt'>) => void;
  appendOutput: (target: string, content: string) => void;
}

export function useAiStream(): UseAiStreamResult {
  const [steps, setSteps] = useState<AiStreamStep[]>([]);
  const [outputs, setOutputs] = useState<Record<string, string>>({});
  const [status, setStatus] = useState<UseAiStreamResult['status']>('idle');
  const [error, setError] = useState<string | null>(null);
  const esRef = useRef<EventSource | null>(null);

  const close = useCallback(() => {
    if (esRef.current) {
      esRef.current.close();
      esRef.current = null;
    }
  }, []);

  const addStep = useCallback((step: Omit<AiStreamStep, 'id' | 'createdAt'>) => {
    const full: AiStreamStep = {
      ...step,
      id: `${Date.now()}-${Math.random().toString(36).slice(2, 9)}`,
      createdAt: Date.now(),
    };
    setSteps((prev) => [...prev, full]);
  }, []);

  const appendOutput = useCallback((target: string, content: string) => {
    setOutputs((prev) => ({
      ...prev,
      [target]: (prev[target] || '') + content,
    }));
  }, []);

  const startStream = useCallback((jobId: string) => {
    close();
    setSteps([]);
    setOutputs({});
    setError(null);
    setStatus('connecting');

    const es = new EventSource(`/api/ai/jobs/${jobId}/stream`);
    esRef.current = es;

    es.onopen = () => {
      setStatus('streaming');
    };

    es.onmessage = (event) => {
      let data: StreamEvent | null = null;
      try {
        data = JSON.parse(event.data) as StreamEvent;
      } catch {
        data = {
          type: 'step',
          status: 'running',
          message: event.data,
        };
      }

      if (!data) return;

      const step: AiStreamStep = {
        id: `${Date.now()}-${Math.random().toString(36).slice(2, 9)}`,
        type: data.type,
        status: data.status,
        message: data.message,
        target: data.target,
        content: data.content,
        createdAt: Date.now(),
      };

      setSteps((prev) => [...prev, step]);

      if (data.type === 'chunk' && data.target && data.content) {
        setOutputs((prev) => ({
          ...prev,
          [data.target as string]: (prev[data.target as string] || '') + data.content,
        }));
      }

      if (data.type === 'done') {
        setStatus('done');
        close();
      }

      if (data.type === 'error') {
        setStatus('error');
        setError(data.message || 'Stream error');
        close();
      }
    };

    es.onerror = () => {
      setStatus('error');
      setError('SSE connection failed');
      close();
    };
  }, [close]);

  const stopStream = useCallback(() => {
    close();
    setStatus('idle');
  }, [close]);

  const clear = useCallback(() => {
    close();
    setSteps([]);
    setOutputs({});
    setStatus('idle');
    setError(null);
  }, [close]);

  return {
    steps,
    outputs,
    status,
    error,
    startStream,
    stopStream,
    clear,
    addStep,
    appendOutput,
  };
}
