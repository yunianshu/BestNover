'use client';

import { useEffect, useState, useRef } from 'react';
import { listProjects } from '@/lib/api/projects';
import { listContextPacks } from '@/lib/api/ai';
import { startAutomation, getAutomationStatus, stopAutomation, getActiveAutomations, type AutomationRequest, type AutomationStatus } from '@/lib/api/automation';
import { Project } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Select } from '@/components/ui/select';
import { Badge } from '@/components/ui/badge';
import { Progress } from '@/components/ui/progress';
import { Play, Square, Loader2 } from 'lucide-react';
import type { ContextPack } from '@/lib/types';

export default function AutomationPage() {
  const [projects, setProjects] = useState<Project[]>([]);
  const [contextPacks, setContextPacks] = useState<ContextPack[]>([]);
  const [projectId, setProjectId] = useState<number | null>(null);
  const [contextPackId, setContextPackId] = useState<number | null>(null);
  const [startChapterNo, setStartChapterNo] = useState<number>(1);
  const [chapterCount, setChapterCount] = useState<number>(3);
  const [mode, setMode] = useState<string>('draft');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [jobId, setJobId] = useState<string | null>(null);
  const [status, setStatus] = useState<AutomationStatus | null>(null);
  const intervalRef = useRef<NodeJS.Timeout | null>(null);

  useEffect(() => {
    async function init() {
      try {
        const projects = await listProjects();
        setProjects(projects);
        if (projects[0]) {
          setProjectId(projects[0].id);
        }
      } catch (e: any) {
        setError(e.message || '加载项目失败');
      }
    }
    init();
  }, []);

  useEffect(() => {
    async function loadPacks() {
      if (!projectId) return;
      try {
        const packs = await listContextPacks(projectId);
        setContextPacks(packs);
        if (packs[0]) {
          setContextPackId(packs[0].id);
          if (packs[0].chapterNo) {
            setStartChapterNo(packs[0].chapterNo);
          }
        }
      } catch (e: any) {
        setError(e.message || '加载上下文包失败');
      }
    }
    loadPacks();
  }, [projectId]);

  useEffect(() => {
    return () => {
      if (intervalRef.current) {
        clearInterval(intervalRef.current);
      }
    };
  }, []);

  // 页面加载时检测是否有正在运行的自动化任务
  useEffect(() => {
    async function detectActive() {
      try {
        const active = await getActiveAutomations();
        if (active.length > 0) {
          const mine = active[0];
          setJobId(mine.jobId);
          setStatus(mine);
          startPolling(mine.jobId);
        }
      } catch (e: any) {
        // 静默忽略，不影响页面主功能
      }
    }
    detectActive();
  }, []);

  function startPolling(id: string) {
    if (intervalRef.current) clearInterval(intervalRef.current);
    intervalRef.current = setInterval(async () => {
      try {
        const s = await getAutomationStatus(id);
        setStatus(s);
        if (s.status === 'success' || s.status === 'failed') {
          if (intervalRef.current) clearInterval(intervalRef.current);
        }
      } catch (e: any) {
        setError(e.message || '获取状态失败');
      }
    }, 2000);
  }

  async function handleStart() {
    if (!projectId || !contextPackId) {
      setError('请选择项目和上下文包');
      return;
    }
    try {
      setLoading(true);
      setError('');
      const req: AutomationRequest = {
        projectId,
        contextPackId,
        startChapterNo,
        chapterCount,
        mode,
      };
      const result = await startAutomation(req);
      setJobId(result.jobId);
      setStatus({ jobId: result.jobId, status: 'running', message: '自动化任务已启动' });
      startPolling(result.jobId);
    } catch (e: any) {
      setError(e.message || '启动失败');
    } finally {
      setLoading(false);
    }
  }

  async function handleStop() {
    if (!jobId) return;
    try {
      await stopAutomation(jobId);
      if (intervalRef.current) clearInterval(intervalRef.current);
      const s = await getAutomationStatus(jobId);
      setStatus(s);
    } catch (e: any) {
      setError(e.message || '停止失败');
    }
  }

  const progress = status?.totalChapters
    ? Math.round(((status.completedChapters || 0) / status.totalChapters) * 100)
    : 0;

  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">自动创作</h1>
        <p className="text-muted-foreground">让 AI 按顺序自动生成多章内容</p>
      </div>

      {error && (
        <div className="rounded-md border border-destructive/50 bg-destructive/10 p-4 text-sm text-destructive">
          {error}
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle>创作参数</CardTitle>
          <CardDescription>配置自动生成任务</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            <div className="space-y-2">
              <Label>项目</Label>
              <Select value={String(projectId ?? '')} onChange={(e) => setProjectId(Number(e.target.value))}>
                {projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </Select>
            </div>
            <div className="space-y-2">
              <Label>上下文包</Label>
              <Select value={String(contextPackId ?? '')} onChange={(e) => setContextPackId(Number(e.target.value))}>
                {contextPacks.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.title || `上下文包 #${c.id}`} {c.chapterNo ? `(第${c.chapterNo}章)` : ''}
                  </option>
                ))}
              </Select>
            </div>
          </div>

          <div className="grid gap-4 md:grid-cols-3">
            <div className="space-y-2">
              <Label>起始章节号</Label>
              <Input
                type="number"
                min={1}
                value={startChapterNo}
                onChange={(e) => setStartChapterNo(Number(e.target.value))}
              />
            </div>
            <div className="space-y-2">
              <Label>生成章数</Label>
              <Input
                type="number"
                min={1}
                value={chapterCount}
                onChange={(e) => setChapterCount(Number(e.target.value))}
              />
            </div>
            <div className="space-y-2">
              <Label>模式</Label>
              <Select value={mode} onChange={(e) => setMode(e.target.value)}>
                <option value="draft">初稿</option>
                <option value="polish">润色</option>
              </Select>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <Button onClick={handleStart} disabled={loading || !projectId || !contextPackId}>
              {loading ? <Loader2 className="mr-2 h-4 w-4 animate-spin" /> : <Play className="mr-2 h-4 w-4" />}
              开始自动创作
            </Button>
            {jobId && (
              <Button variant="outline" onClick={handleStop}>
                <Square className="mr-2 h-4 w-4" />
                停止
              </Button>
            )}
          </div>
        </CardContent>
      </Card>

      {jobId && status && (
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              任务状态
              <Badge variant={status.status === 'success' ? 'default' : status.status === 'failed' ? 'destructive' : 'outline'}>
                {status.status}
              </Badge>
            </CardTitle>
            <CardDescription>Job ID: {jobId}</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <p className="text-sm text-muted-foreground">{status.message}</p>
            {status.currentChapter ? (
              <p className="text-base">当前进度：第 <span className="font-bold text-primary">{status.currentChapter}</span> 章</p>
            ) : null}
            {status.totalChapters && status.completedChapters !== undefined ? (
              <div className="space-y-1">
                <div className="flex justify-between text-xs text-muted-foreground">
                  <span>本批（共 {status.totalChapters} 章）</span>
                  <span>{status.completedChapters} / {status.totalChapters}</span>
                </div>
                <Progress value={progress} />
              </div>
            ) : null}
          </CardContent>
        </Card>
      )}
    </div>
  );
}
