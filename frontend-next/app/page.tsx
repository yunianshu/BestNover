'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import {
  FileText,
  AlertTriangle,
  Bot,
  GitCommitHorizontal,
  ListTodo,
} from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { listProjects } from '@/lib/api/projects';
import { listChapters } from '@/lib/api/chapters';
import { listForeshadowings } from '@/lib/api/foreshadowings';
import { listTasks } from '@/lib/api/tasks';
import { Project, Chapter, Foreshadowing, Task } from '@/lib/types';

export default function HomePage() {
  const [project, setProject] = useState<Project | null>(null);
  const [chapters, setChapters] = useState<Chapter[]>([]);
  const [foreshadowings, setForeshadowings] = useState<Foreshadowing[]>([]);
  const [tasks, setTasks] = useState<Task[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    async function load() {
      try {
        const projects = await listProjects();
        const first = projects[0] || null;
        setProject(first);
        if (first) {
          const [c, f, t] = await Promise.all([
            listChapters(first.id),
            listForeshadowings(first.id),
            listTasks(first.id),
          ]);
          setChapters(c);
          setForeshadowings(f);
          setTasks(t);
        }
      } finally {
        setLoading(false);
      }
    }
    load();
  }, []);

  const pendingChapters = chapters.filter((c) => c.status === 'draft');
  const highRiskForeshadowings = foreshadowings.filter(
    (f) => f.riskLevel === 'high' && f.currentStatus !== '已回收'
  );
  const incompleteTasks = tasks.filter((t) => t.status !== 'completed' && t.status !== 'done');

  const cards = [
    { title: '待定稿章节', icon: FileText, count: pendingChapters.length, hint: '最近草稿' },
    { title: '高风险伏笔', icon: AlertTriangle, count: highRiskForeshadowings.length, hint: '未回收高风险' },
    { title: 'AI 味偏高章节', icon: Bot, count: 0, hint: '待接入 AI 味评分' },
    { title: '待确认 Commit', icon: GitCommitHorizontal, count: 0, hint: '已抽取未应用' },
    { title: '未完成任务', icon: ListTodo, count: incompleteTasks.length, hint: 'pending / in_progress' },
  ];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">AI Command Center</h1>
        <p className="text-sm text-muted-foreground">
          {project ? `当前项目：${project.name}` : '今日建议处理与全局创作状态概览'}
        </p>
      </div>

      <div className="flex items-center gap-3">
        <Button asChild>
          <Link href="/writing-studio">进入 AI 写作室</Link>
        </Button>
        <Button variant="outline" asChild>
          <Link href="/projects">项目管理</Link>
        </Button>
      </div>

      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5">
        {cards.map((card) => {
          const Icon = card.icon;
          return (
            <Card key={card.title}>
              <CardHeader className="pb-2">
                <CardTitle className="flex items-center gap-2 text-base font-medium">
                  <Icon className="h-4 w-4 text-primary" />
                  {card.title}
                </CardTitle>
              </CardHeader>
              <CardContent>
                <div className="text-3xl font-bold">{card.count}</div>
                <p className="text-xs text-muted-foreground">{card.hint}</p>
              </CardContent>
            </Card>
          );
        })}
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>项目列表</CardTitle>
          </CardHeader>
          <CardContent>
            {loading ? (
              <p className="text-sm text-muted-foreground">加载中……</p>
            ) : !project ? (
              <div className="space-y-3">
                <p className="text-sm text-muted-foreground">暂无项目，请先创建一个项目。</p>
                <Button size="sm" asChild>
                  <Link href="/projects">创建项目</Link>
                </Button>
              </div>
            ) : (
              <div className="space-y-2">
                <div className="flex items-center justify-between rounded-md border p-3">
                  <div>
                    <div className="font-medium">{project.name}</div>
                    <div className="text-xs text-muted-foreground">
                      {project.genre} · {project.currentWords || 0} / {project.targetWords || '-'} 字
                    </div>
                  </div>
                  <Badge variant="outline">{project.status}</Badge>
                </div>
              </div>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>AI 建议</CardTitle>
          </CardHeader>
          <CardContent>
            <ul className="list-disc space-y-1 pl-4 text-sm text-muted-foreground">
              <li>创建项目并维护小说圣经、角色与伏笔。</li>
              <li>在任务中心创建“写第 1 章”任务。</li>
              <li>进入 AI 写作室，选择任务生成上下文包并生成正文。</li>
              <li>生成 Chapter Commit 并确认应用，更新长期记忆。</li>
            </ul>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
