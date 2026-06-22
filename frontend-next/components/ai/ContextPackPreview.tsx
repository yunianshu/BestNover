'use client';

import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';
import type { ContextPack } from '@/lib/types';

interface ContextPackPreviewProps {
  contextPack?: ContextPack | null;
  className?: string;
}

export function ContextPackPreview({ contextPack, className }: ContextPackPreviewProps) {
  if (!contextPack) {
    return (
      <Card className={cn('h-full', className)}>
        <CardHeader>
          <CardTitle>上下文包</CardTitle>
        </CardHeader>
        <CardContent>
          <p className="text-sm text-muted-foreground">尚未生成上下文包。</p>
        </CardContent>
      </Card>
    );
  }

  return (
    <Card className={cn('h-full overflow-hidden', className)}>
      <CardHeader className="pb-3">
        <div className="flex items-center justify-between">
          <CardTitle>{contextPack.title || `上下文包 #${contextPack.id}`}</CardTitle>
          <div className="flex gap-2">
            <Badge variant="secondary">token ≈ {contextPack.tokenEstimate || '-'}</Badge>
            <Badge variant="outline">{contextPack.status}</Badge>
          </div>
        </div>
      </CardHeader>
      <CardContent className="space-y-4">
        {contextPack.items && contextPack.items.length > 0 && (
          <div className="space-y-2">
            <h4 className="text-sm font-semibold">上下文来源</h4>
            <div className="grid gap-2">
              {contextPack.items.map((item) => (
                <div
                  key={item.id}
                  className="rounded-md border bg-muted/50 p-2 text-sm"
                >
                  <div className="flex items-center justify-between">
                    <span className="font-medium">{item.title || item.itemType}</span>
                    <Badge variant="outline" className="text-xs">
                      {item.itemType}
                    </Badge>
                  </div>
                  <div className="mt-1 line-clamp-3 text-xs text-muted-foreground">
                    {item.content}
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}
        <div className="space-y-2">
          <h4 className="text-sm font-semibold">上下文正文</h4>
          <div className="max-h-[400px] overflow-auto whitespace-pre-wrap rounded-md border bg-muted/30 p-3 text-sm">
            {contextPack.content}
          </div>
        </div>
      </CardContent>
    </Card>
  );
}
