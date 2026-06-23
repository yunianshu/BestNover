'use client';

import { useState } from 'react';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { generateOutline, OutlineGenerateResponse } from '@/lib/api/outlines';

export default function OutlinesPage() {
  const [projectId, setProjectId] = useState('2');
  const [chapterNo, setChapterNo] = useState('1');
  const [premise, setPremise] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState<OutlineGenerateResponse | null>(null);

  async function handleGenerate(e: React.FormEvent) {
    e.preventDefault();
    setLoading(true);
    setError('');
    setResult(null);
    try {
      const data = await generateOutline(Number(projectId), Number(chapterNo), premise);
      setResult(data);
    } catch (e: any) {
      setError(e.message || '生成失败');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">大纲管理</h1>
        <p className="text-muted-foreground">多候选赛马生成单章大纲,经 LLM 审查达标后发布</p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>生成大纲</CardTitle>
          <CardDescription>输入项目和章节信息,系统将跑多候选赛马(2候选×2轮)生成并通过审查的大纲</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleGenerate} className="space-y-4">
            <div className="grid grid-cols-2 gap-4">
              <div className="space-y-2">
                <label className="text-sm font-medium">项目 ID</label>
                <Input value={projectId} onChange={(e) => setProjectId(e.target.value)} placeholder="2" />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">章节号</label>
                <Input value={chapterNo} onChange={(e) => setChapterNo(e.target.value)} placeholder="1" />
              </div>
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">故事设定 (premise)</label>
              <Textarea
                value={premise}
                onChange={(e) => setPremise(e.target.value)}
                placeholder="少年林照夜在玄幻世界寻找父亲留下的断剑,踏上寻剑之路..."
                rows={3}
              />
            </div>
            <Button type="submit" disabled={loading}>
              {loading ? '赛马生成中(可能需 2-5 分钟)...' : '生成大纲'}
            </Button>
          </form>
        </CardContent>
      </Card>

      {error && (
        <Card className="border-destructive">
          <CardContent className="pt-6 text-destructive">{error}</CardContent>
        </Card>
      )}

      {result && (
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              生成结果
              <Badge variant={result.status === 'success' ? 'default' : 'destructive'}>
                {result.status}
              </Badge>
              {result.score !== undefined && (
                <Badge variant="secondary">评分 {result.score}</Badge>
              )}
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            {result.outlineId && (
              <div className="text-sm text-muted-foreground">大纲 ID: {result.outlineId} · 章节 {result.chapterNo}</div>
            )}
            {result.title && <div className="font-medium">{result.title}</div>}
            {result.summary && (
              <div className="text-sm leading-relaxed bg-muted/50 p-3 rounded-md">{result.summary}</div>
            )}
            {result.message && <div className="text-sm text-muted-foreground">{result.message}</div>}
          </CardContent>
        </Card>
      )}
    </div>
  );
}
