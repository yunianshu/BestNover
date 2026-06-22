'use client';

import { useEffect, useState } from 'react';
import { listProjects } from '@/lib/api/projects';
import { listForeshadowings, createForeshadowing, updateForeshadowing, deleteForeshadowing } from '@/lib/api/foreshadowings';
import { Project, Foreshadowing } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Select } from '@/components/ui/select';
import { Badge } from '@/components/ui/badge';
import { Trash2 } from 'lucide-react';

const statusOptions = [
  '未埋设',
  '已埋设',
  '已强化',
  '半揭示',
  '已回收',
  '废弃',
  '冲突',
];

const riskOptions = ['low', 'medium', 'high'];

export default function ForeshadowingsPage() {
  const [projects, setProjects] = useState<Project[]>([]);
  const [projectId, setProjectId] = useState<number | null>(null);
  const [foreshadowings, setForeshadowings] = useState<Foreshadowing[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [form, setForm] = useState<Partial<Foreshadowing>>({
    currentStatus: '未埋设',
    riskLevel: 'medium',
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
        const data = await listForeshadowings(projectId);
        setForeshadowings(data);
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
      await createForeshadowing(projectId, form);
      setForm({ currentStatus: '未埋设', riskLevel: 'medium' });
      const data = await listForeshadowings(projectId);
      setForeshadowings(data);
    } catch (e: any) {
      setError(e.message || '创建失败');
    }
  }

  async function updateStatus(f: Foreshadowing, status: string) {
    try {
      await updateForeshadowing(f.id, { currentStatus: status });
      const data = await listForeshadowings(projectId!);
      setForeshadowings(data);
    } catch (e: any) {
      setError(e.message || '更新失败');
    }
  }

  async function handleDelete(id: number) {
    try {
      await deleteForeshadowing(id);
      const data = await listForeshadowings(projectId!);
      setForeshadowings(data);
    } catch (e: any) {
      setError(e.message || '删除失败');
    }
  }

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">伏笔管理</h1>
          <p className="text-muted-foreground">追踪伏笔埋设、强化与回收状态</p>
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
          <CardTitle>新建伏笔</CardTitle>
          <CardDescription>记录一条新伏笔</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleCreate} className="space-y-4">
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">编号</label>
                <Input
                  value={form.code || ''}
                  onChange={(e) => setForm({ ...form, code: e.target.value })}
                  placeholder="F001"
                  required
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">标题</label>
                <Input
                  value={form.title || ''}
                  onChange={(e) => setForm({ ...form, title: e.target.value })}
                  required
                />
              </div>
            </div>
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">类型</label>
                <Input
                  value={form.type || ''}
                  onChange={(e) => setForm({ ...form, type: e.target.value })}
                  placeholder="物品 / 人物 / 事件"
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">风险等级</label>
                <Select
                  value={form.riskLevel || 'medium'}
                  onChange={(e) => setForm({ ...form, riskLevel: e.target.value })}
                >
                  {riskOptions.map((r) => (
                    <option key={r} value={r}>
                      {r}
                    </option>
                  ))}
                </Select>
              </div>
            </div>
            <div className="grid gap-4 md:grid-cols-3">
              <div className="space-y-2">
                <label className="text-sm font-medium">埋设章节</label>
                <Input
                  type="number"
                  value={form.plantedChapterNo || ''}
                  onChange={(e) => setForm({ ...form, plantedChapterNo: Number(e.target.value) })}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">预计回收章节</label>
                <Input
                  type="number"
                  value={form.expectedPayoffChapterNo || ''}
                  onChange={(e) => setForm({ ...form, expectedPayoffChapterNo: Number(e.target.value) })}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">状态</label>
                <Select
                  value={form.currentStatus || '未埋设'}
                  onChange={(e) => setForm({ ...form, currentStatus: e.target.value })}
                >
                  {statusOptions.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </Select>
              </div>
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">备注 / 回收方式</label>
              <Textarea
                value={form.notes || ''}
                onChange={(e) => setForm({ ...form, notes: e.target.value })}
                rows={3}
              />
            </div>
            <Button type="submit">创建伏笔</Button>
          </form>
        </CardContent>
      </Card>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold">伏笔列表</h2>
        {loading ? (
          <p className="text-muted-foreground">加载中……</p>
        ) : foreshadowings.length === 0 ? (
          <p className="text-muted-foreground">暂无伏笔</p>
        ) : (
          foreshadowings.map((f) => (
            <Card key={f.id}>
              <CardContent className="p-4 space-y-2">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <h3 className="font-semibold">
                      {f.code} {f.title}
                    </h3>
                    <Badge variant={f.riskLevel === 'high' ? 'destructive' : 'outline'}>{f.riskLevel}</Badge>
                  </div>
                  <div className="flex items-center gap-2">
                    <Select
                      value={f.currentStatus || '未埋设'}
                      onChange={(e) => updateStatus(f, e.target.value)}
                      className="w-32"
                    >
                      {statusOptions.map((s) => (
                        <option key={s} value={s}>
                          {s}
                        </option>
                      ))}
                    </Select>
                    <Button
                      variant="ghost"
                      size="icon"
                      className="text-destructive hover:bg-destructive/10"
                      onClick={() => handleDelete(f.id!)}
                      title="删除伏笔"
                    >
                      <Trash2 className="h-4 w-4" />
                    </Button>
                  </div>
                </div>
                <p className="text-sm text-muted-foreground">
                  埋设 {f.plantedChapterNo || '-'} · 预计回收 {f.expectedPayoffChapterNo || '-'}
                </p>
                <p className="text-sm text-muted-foreground whitespace-pre-wrap">{f.notes}</p>
              </CardContent>
            </Card>
          ))
        )}
      </div>
    </div>
  );
}
