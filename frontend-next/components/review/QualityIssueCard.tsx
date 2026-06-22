'use client';

import { AlertTriangle } from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';
import type { QualityIssue } from '@/lib/types';

interface QualityIssueCardProps {
  issue: QualityIssue;
  onIgnore?: (issue: QualityIssue) => void;
  onFix?: (issue: QualityIssue) => void;
  className?: string;
}

const severityColor: Record<string, string> = {
  critical: 'bg-red-100 text-red-700 border-red-200',
  high: 'bg-orange-100 text-orange-700 border-orange-200',
  medium: 'bg-yellow-100 text-yellow-700 border-yellow-200',
  low: 'bg-blue-100 text-blue-700 border-blue-200',
};

export function QualityIssueCard({
  issue,
  onIgnore,
  onFix,
  className,
}: QualityIssueCardProps) {
  return (
    <Card className={cn('border-l-4 border-l-primary', className)}>
      <CardHeader className="pb-2">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2">
            <AlertTriangle className="h-4 w-4 text-primary" />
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
        <p className="text-sm">{issue.description}</p>
        {issue.suggestion ? (
          <div className="rounded-md bg-muted p-2 text-sm text-muted-foreground">
            <span className="font-medium">建议：</span>
            {issue.suggestion}
          </div>
        ) : null}
        <div className="flex gap-2 pt-1">
          {onFix && (
            <Button size="sm" variant="default" onClick={() => onFix(issue)}>
              让 AI 重写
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
