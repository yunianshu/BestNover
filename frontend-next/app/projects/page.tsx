'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { listProjects, createProject, deleteProject } from '@/lib/api/projects';
import { Project } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { Trash2 } from 'lucide-react';

export default function ProjectsPage() {
  const [projects, setProjects] = useState<Project[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [form, setForm] = useState<Partial<Project>>({});

  async function load() {
    try {
      setLoading(true);
      const data = await listProjects();
      setProjects(data);
    } catch (e: any) {
      setError(e.message || '加载失败');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    try {
      await createProject(form);
      setForm({});
      await load();
    } catch (e: any) {
      setError(e.message || '创建失败');
    }
  }

  async function handleDelete(id: number) {
    try {
      await deleteProject(id);
      await load();
    } catch (e: any) {
      setError(e.message || '删除失败');
    }
  }

  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">项目管理</h1>
        <p className="text-muted-foreground">创建和管理你的长篇小说项目</p>
      </div>

      {error && (
        <div className="rounded-md border border-destructive/50 bg-destructive/10 p-4 text-sm text-destructive">
          {error}
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle>新建项目</CardTitle>
          <CardDescription>填写项目基本信息</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">项目名称</label>
                <Input
                  value={form.name || ''}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  placeholder="例如：仙道长生录"
                  required
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">题材</label>
                <Input
                  value={form.genre || ''}
                  onChange={(e) => setForm({ ...form, genre: e.target.value })}
                  placeholder="例如：玄幻 / 仙侠"
                />
              </div>
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">目标字数</label>
              <Input
                type="number"
                value={form.targetWords || ''}
                onChange={(e) => setForm({ ...form, targetWords: Number(e.target.value) })}
                placeholder="1000000"
              />
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">风格描述</label>
              <Textarea
                value={form.style || ''}
                onChange={(e) => setForm({ ...form, style: e.target.value })}
                placeholder="例如：热血、黑暗、轻松、悬疑……"
              />
            </div>
            <Button type="submit">创建项目</Button>
          </form>
        </CardContent>
      </Card>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold">项目列表</h2>
        {loading ? (
          <p className="text-muted-foreground">加载中……</p>
        ) : projects.length === 0 ? (
          <p className="text-muted-foreground">暂无项目</p>
        ) : (
          projects.map((p) => (
            <Card key={p.id} className="hover:shadow-md transition-shadow">
              <CardContent className="p-4 flex items-center justify-between">
                <div>
                  <h3 className="font-semibold">{p.name}</h3>
                  <p className="text-sm text-muted-foreground">
                    {p.genre} · 目标 {p.targetWords?.toLocaleString()} 字 · 当前 {p.currentWords?.toLocaleString()} 字
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <Badge variant="secondary">{p.status}</Badge>
                  <Button variant="outline" size="sm" asChild>
                    <Link href={`/projects/${p.id}`}>详情</Link>
                  </Button>
                  <Button
                    variant="ghost"
                    size="icon"
                    className="text-destructive hover:bg-destructive/10"
                    onClick={() => handleDelete(p.id!)}
                    title="删除项目"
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
