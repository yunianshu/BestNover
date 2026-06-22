'use client';

import { useEffect, useState } from 'react';
import { listProjects } from '@/lib/api/projects';
import { listTasks, createTask, completeTask, updateTask, deleteTask } from '@/lib/api/tasks';
import { Project, Task } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Select } from '@/components/ui/select';
import { Badge } from '@/components/ui/badge';
import { CheckCircle2, Trash2 } from 'lucide-react';

const taskTypes = [
  'write_chapter',
  'revise_chapter',
  'payoff_foreshadowing',
  'strengthen_foreshadowing',
  'fix_contradiction',
  'deai_rewrite',
  'quality_revision',
];

const priorities = ['low', 'medium', 'high', 'urgent'];
const statuses = ['pending', 'in_progress', 'completed', 'cancelled'];

export default function TasksPage() {
  const [projects, setProjects] = useState<Project[]>([]);
  const [projectId, setProjectId] = useState<number | null>(null);
  const [tasks, setTasks] = useState<Task[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [form, setForm] = useState<Partial<Task>>({
    taskType: 'write_chapter',
    priority: 'medium',
    status: 'pending',
  });

  useEffect(() => {
    async function init() {
      try {
        const projects = await listProjects();
        setProjects(projects);
        const params = new URLSearchParams(window.location.search);
        const pid = Number(params.get('projectId'));
        if (pid) {
          setProjectId(pid);
        } else if (projects[0]) {
          setProjectId(projects[0].id);
        }
      } catch (e: any) {
        setError(e.message || '加载失败');
      } finally {
        setLoading(false);
      }
    }
    init();
  }, []);

  useEffect(() => {
    async function load() {
      if (!projectId) return;
      try {
        setLoading(true);
        const data = await listTasks(projectId);
        setTasks(data);
      } catch (e: any) {
        setError(e.message || '加载失败');
      } finally {
        setLoading(false);
      }
    }
    load();
  }, [projectId]);

  function handleProjectChange(pid: number) {
    setProjectId(pid);
    const url = new URL(window.location.href);
    url.searchParams.set('projectId', String(pid));
    window.history.replaceState({}, '', url.toString());
  }

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    if (!projectId) return;
    try {
      await createTask(projectId, form);
      setForm({ taskType: 'write_chapter', priority: 'medium', status: 'pending' });
      const data = await listTasks(projectId);
      setTasks(data);
    } catch (e: any) {
      setError(e.message || '创建失败');
    }
  }

  async function handleComplete(task: Task) {
    try {
      await completeTask(task.id);
      const data = await listTasks(projectId!);
      setTasks(data);
    } catch (e: any) {
      setError(e.message || '完成任务失败');
    }
  }

  async function updateStatus(task: Task, status: string) {
    try {
      await updateTask(task.id, { status });
      const data = await listTasks(projectId!);
      setTasks(data);
    } catch (e: any) {
      setError(e.message || '更新失败');
    }
  }

  async function handleDelete(id: number) {
    try {
      await deleteTask(id);
      const data = await listTasks(projectId!);
      setTasks(data);
    } catch (e: any) {
      setError(e.message || '删除失败');
    }
  }

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">任务中心</h1>
          <p className="text-muted-foreground">管理写作、修改、伏笔与审稿任务</p>
        </div>
        <Select
          value={String(projectId ?? '')}
          onChange={(e) => handleProjectChange(Number(e.target.value))}
          className="w-56"
        >
          {projects.map((p) => (
            <option key={p.id} value={p.id}>
              {p.name}
            </option>
          ))}
        </Select>
      </div>

      {error && (
        <div className="rounded-md border border-destructive/50 bg-destructive/10 p-4 text-sm text-destructive">
          {error}
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle>新建任务</CardTitle>
          <CardDescription>创建本章写作或修改任务</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleCreate} className="space-y-4">
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">任务类型</label>
                <Select
                  value={form.taskType || 'write_chapter'}
                  onChange={(e) => setForm({ ...form, taskType: e.target.value })}
                >
                  {taskTypes.map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </Select>
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">优先级</label>
                <Select
                  value={form.priority || 'medium'}
                  onChange={(e) => setForm({ ...form, priority: e.target.value })}
                >
                  {priorities.map((p) => (
                    <option key={p} value={p}>
                      {p}
                    </option>
                  ))}
                </Select>
              </div>
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">标题</label>
              <Input
                value={form.title || ''}
                onChange={(e) => setForm({ ...form, title: e.target.value })}
                placeholder="例如：写第 128 章"
                required
              />
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">描述</label>
              <Textarea
                value={form.description || ''}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                rows={3}
              />
            </div>
            <div className="grid gap-4 md:grid-cols-3">
              <div className="space-y-2">
                <label className="text-sm font-medium">关联章节号</label>
                <Input
                  type="number"
                  value={form.relatedChapterNo || ''}
                  onChange={(e) => setForm({ ...form, relatedChapterNo: Number(e.target.value) })}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">截止章节</label>
                <Input
                  type="number"
                  value={form.dueChapterNo || ''}
                  onChange={(e) => setForm({ ...form, dueChapterNo: Number(e.target.value) })}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">关联伏笔 ID</label>
                <Input
                  value={form.relatedForeshadowingIds || ''}
                  onChange={(e) => setForm({ ...form, relatedForeshadowingIds: e.target.value })}
                  placeholder="F001,F002"
                />
              </div>
            </div>
            <Button type="submit">创建任务</Button>
          </form>
        </CardContent>
      </Card>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold">任务列表</h2>
        {loading ? (
          <p className="text-muted-foreground">加载中……</p>
        ) : tasks.length === 0 ? (
          <p className="text-muted-foreground">暂无任务</p>
        ) : (
          tasks.map((t) => (
            <Card key={t.id}>
              <CardContent className="p-4 flex items-start justify-between gap-4">
                <div className="space-y-1">
                  <div className="flex items-center gap-2">
                    <h3 className="font-semibold">{t.title}</h3>
                    <Badge variant="outline">{t.taskType}</Badge>
                    <Badge variant={t.priority === 'high' || t.priority === 'urgent' ? 'destructive' : 'secondary'}>
                      {t.priority}
                    </Badge>
                  </div>
                  <p className="text-sm text-muted-foreground">{t.description}</p>
                  <p className="text-xs text-muted-foreground">
                    章节 {t.relatedChapterNo || '-'} · 截止 {t.dueChapterNo || '-'} · 状态
                    <Select
                      value={t.status || 'pending'}
                      onChange={(e) => updateStatus(t, e.target.value)}
                      className="ml-1 w-28 inline-block"
                    >
                      {statuses.map((s) => (
                        <option key={s} value={s}>
                          {s}
                        </option>
                      ))}
                    </Select>
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  {t.status !== 'completed' && (
                    <Button variant="outline" size="sm" onClick={() => handleComplete(t)}>
                      <CheckCircle2 className="mr-1 h-4 w-4" />
                      完成
                    </Button>
                  )}
                  <Button
                    variant="ghost"
                    size="icon"
                    className="text-destructive hover:bg-destructive/10"
                    onClick={() => handleDelete(t.id!)}
                    title="删除任务"
                  >
                    <Trash2 className="h-4 w-4" />
                  </Button>
                </div>
              </CardContent>
            </Card>
          ))
        )}
      </div>
    </div>
  );
}
