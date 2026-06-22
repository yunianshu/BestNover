'use client';

import { Loader2, CheckCircle2, XCircle, Circle } from 'lucide-react';
import { cn } from '@/lib/utils';
import type { AiStreamStep } from '@/lib/ai/useAiStream';

interface StreamingTaskStepsProps {
  steps: AiStreamStep[];
  className?: string;
}

export function StreamingTaskSteps({ steps, className }: StreamingTaskStepsProps) {
  return (
    <div className={cn('space-y-2', className)}>
      {steps.length === 0 && (
        <div className="text-sm text-muted-foreground">等待 AI 任务启动……</div>
      )}
      {steps.map((step, idx) => (
        <div
          key={step.id || idx}
          className="flex items-start gap-3 rounded-lg border bg-card p-3 text-sm shadow-sm"
        >
          <div className="mt-0.5 shrink-0">
            {step.type === 'done' ? (
              <CheckCircle2 className="h-4 w-4 text-green-500" />
            ) : step.type === 'error' ? (
              <XCircle className="h-4 w-4 text-destructive" />
            ) : step.status === 'running' ? (
              <Loader2 className="h-4 w-4 animate-spin text-primary" />
            ) : (
              <Circle className="h-4 w-4 text-muted-foreground" />
            )}
          </div>
          <div className="flex-1">
            <div className="font-medium">
              {step.message || step.type}
              {step.target ? (
                <span className="ml-2 text-xs text-muted-foreground">({step.target})</span>
              ) : null}
            </div>
            {step.content ? (
              <div className="mt-1 max-h-24 overflow-auto whitespace-pre-wrap text-xs text-muted-foreground">
                {step.content}
              </div>
            ) : null}
          </div>
        </div>
      ))}
    </div>
  );
}
