'use client';

import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';

export default function QualityReviewPage() {
  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">质量审稿</h1>
        <p className="text-muted-foreground">MVP 阶段请在 AI 写作室中查看质量审稿结果</p>
      </div>
      <Card>
        <CardHeader>
          <CardTitle>审稿中心</CardTitle>
          <CardDescription>当前版本的质量审稿卡片集成在写作间</CardDescription>
        </CardHeader>
        <CardContent>
          <p className="text-sm text-muted-foreground">
            进入 <strong>AI 写作室</strong>，选择章节并点击“质量检查”即可查看问题卡片。
          </p>
        </CardContent>
      </Card>
    </div>
  );
}
