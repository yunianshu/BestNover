import { Sparkles } from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';

export function CopilotPlaceholder() {
  return (
    <aside className="w-80 flex-shrink-0 border-l bg-slate-50 dark:bg-slate-950 p-4 hidden xl:flex flex-col">
      <Card className="flex-1">
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-sm">
            <Sparkles className="h-4 w-4" />
            AI Copilot
          </CardTitle>
        </CardHeader>
        <CardContent>
          <p className="text-sm text-muted-foreground">
            AI 助手面板占位。后续将接入对话、流式任务状态、审稿建议与伏笔提醒。
          </p>
        </CardContent>
      </Card>
    </aside>
  );
}
