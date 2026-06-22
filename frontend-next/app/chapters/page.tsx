'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { listProjects } from '@/lib/api/projects';
import { listChapters, createChapter, deleteChapter } from '@/lib/api/chapters';
import { Project, Chapter } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select } from '@/components/ui/select';
import { Trash2 } from 'lucide-react';

export default function ChaptersPage() {
  const [projects, setProjects] = useState<Project[]>([]);
  const [projectId, setProjectId] = useState<number | null>(null);
  const [chapters, setChapters] = useState<Chapter[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [form, setForm] = useState<Partial<Chapter>>({});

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
        const data = await listChapters(projectId);
        setChapters(data);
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
      await createChapter(projectId, form);
      setForm({});
      const data = await listChapters(projectId);
      setChapters(data);
    } catch (e: any) {
      setError(e.message || '创建失败');
    }
  }

  async function handleDelete(id: number) {
    try {
      await deleteChapter(id);
      if (projectId) {
        const data = await listChapters(projectId);
        setChapters(data);
      }
    } catch (e: any) {
      setError(e.message || '删除失败');
    }
  }

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">章节管理</h1>
          <p className="text-muted-foreground">创建和编辑小说章节</p>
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
          <CardTitle>新建章节</CardTitle>
          <CardDescription>创建章节占位，正文可在编辑页补充</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleCreate} className="space-y-4">
            <div className="grid gap-4 md:grid-cols-3">
              <div className="space-y-2">
                <label className="text-sm font-medium">卷号</label>
                <Input
                  type="number"
                  value={form.volumeNo || ''}
                  onChange={(e) => setForm({ ...form, volumeNo: Number(e.target.value) })}
                  placeholder="1"
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">章节号</label>
                <Input
                  type="number"
                  value={form.chapterNo || ''}
                  onChange={(e) => setForm({ ...form, chapterNo: Number(e.target.value) })}
                  placeholder="1"
                  required
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">标题</label>
                <Input
                  value={form.title || ''}
                  onChange={(e) => setForm({ ...form, title: e.target.value })}
                  placeholder="章节标题"
                />
              </div>
            </div>
            <Button type="submit">创建章节</Button>
          </form>
        </CardContent>
      </Card>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold">章节列表</h2>
        {loading ? (
          <p className="text-muted-foreground">加载中……</p>
        ) : chapters.length === 0 ? (
          <p className="text-muted-foreground">暂无章节</p>
        ) : (
          chapters.map((c) => (
            <Card key={c.id} className="hover:shadow-md transition-shadow">
              <CardContent className="p-4 flex items-center justify-between">
                <div>
                  <h3 className="font-semibold">
                    第 {c.chapterNo} 章 {c.title}
                  </h3>
                  <p className="text-sm text-muted-foreground">
                    字数 {c.wordCount || 0} · 状态
                    <Badge variant="outline" className="ml-1">
                      {c.status}
                    </Badge>
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <Button variant="outline" size="sm" asChild>
                    <Link href={`/chapters/${c.id}?projectId=${projectId}`}>编辑</Link>
                  </Button>
                  <Button
                    variant="ghost"
                    size="icon"
                    className="text-destructive hover:bg-destructive/10"
                    onClick={() => handleDelete(c.id!)}
                    title="删除章节"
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
