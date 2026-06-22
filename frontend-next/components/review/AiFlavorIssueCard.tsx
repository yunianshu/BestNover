'use client';

import { Sparkles } from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';
import type { AiFlavorIssue } from '@/lib/types';

interface AiFlavorIssueCardProps {
  issue: AiFlavorIssue;
  onApply?: (issue: AiFlavorIssue) => void;
  onRegenerate?: (issue: AiFlavorIssue) => void;
  onIgnore?: (issue: AiFlavorIssue) => void;
  className?: string;
}

const severityColor: Record<string, string> = {
  critical: 'bg-red-100 text-red-700 border-red-200',
  high: 'bg-orange-100 text-orange-700 border-orange-200',
  medium: 'bg-yellow-100 text-yellow-700 border-yellow-200',
  low: 'bg-blue-100 text-blue-700 border-blue-200',
};

export function AiFlavorIssueCard({
  issue,
  onApply,
  onRegenerate,
  onIgnore,
  className,
}: AiFlavorIssueCardProps) {
  return (
    <Card className={cn('border-l-4 border-l-purple-500', className)}>
      <CardHeader className="pb-2">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2">
            <Sparkles className="h-4 w-4 text-purple-500" />
            <CardTitle className="text-base">{issue.issueType}</CardTitle>
          </div>
          <Badge
            variant="outline"
            className={cn(
              'text-xs capitalize',
              severityColor[issue.severity || ''] || ''
            )}
          >
            {issue.severity}
          </Badge>
        </div>
        {issue.location ? (
          <p className="text-xs text-muted-foreground">位置：{issue.location}</p>
        ) : null}
      </CardHeader>
      <CardContent className="space-y-2">
        {issue.originalText ? (
          <div className="rounded-md bg-muted p-2 text-sm">
            <span className="font-medium">原文：</span>
            {issue.originalText}
          </div>
        ) : null}
        <p className="text-sm text-muted-foreground">{issue.problem}</p>
        {issue.suggestion ? (
          <div className="text-sm">
            <span className="font-medium">修改策略：</span>
            {issue.suggestion}
          </div>
        ) : null}
        {issue.revisedText ? (
          <div className="rounded-md border border-purple-200 bg-purple-50 p-2 text-sm dark:bg-purple-950/30">
            <span className="font-medium">AI 重写：</span>
            {issue.revisedText}
          </div>
        ) : null}
        <div className="flex flex-wrap gap-2 pt-1">
          {onApply && (
            <Button size="sm" variant="default" onClick={() => onApply(issue)}>
              应用
            </Button>
          )}
          {onRegenerate && (
            <Button size="sm" variant="secondary" onClick={() => onRegenerate(issue)}>
              重新生成
            </Button>
          )}
          {onIgnore && (
            <Button size="sm" variant="outline" onClick={() => onIgnore(issue)}>
              忽略
            </Button>
          )}
        </div>
      </CardContent>
    </Card>
  );
}
