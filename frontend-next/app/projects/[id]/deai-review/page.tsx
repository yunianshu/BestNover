'use client';

import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';

export default function DeAiReviewPage() {
  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">去 AI 化</h1>
        <p className="text-muted-foreground">MVP 阶段请在 AI 写作室中查看去 AI 化检测结果</p>
      </div>
      <Card>
        <CardHeader>
          <CardTitle>去 AI 化中心</CardTitle>
          <CardDescription>当前版本的去 AI 化问题卡片集成在写作间</CardDescription>
        </CardHeader>
        <CardContent>
          <p className="text-sm text-muted-foreground">
            进入 <strong>AI 写作室</strong>，选择章节并点击“去 AI 化检查”即可查看问题卡片。
          </p>
        </CardContent>
      </Card>
    </div>
  );
}
