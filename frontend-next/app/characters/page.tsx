'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { listProjects } from '@/lib/api/projects';
import { listCharacters, createCharacter, deleteCharacter } from '@/lib/api/characters';
import { Project, Character } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Select } from '@/components/ui/select';
import { Trash2 } from 'lucide-react';

export default function CharactersPage() {
  const [projects, setProjects] = useState<Project[]>([]);
  const [projectId, setProjectId] = useState<number | null>(null);
  const [characters, setCharacters] = useState<Character[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [form, setForm] = useState<Partial<Character>>({});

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
        const data = await listCharacters(projectId);
        setCharacters(data);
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
      await createCharacter(projectId, form);
      setForm({});
      const data = await listCharacters(projectId);
      setCharacters(data);
    } catch (e: any) {
      setError(e.message || '创建失败');
    }
  }

  async function handleDelete(id: number) {
    try {
      await deleteCharacter(id);
      if (projectId) {
        const data = await listCharacters(projectId);
        setCharacters(data);
      }
    } catch (e: any) {
      setError(e.message || '删除失败');
    }
  }

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">角色管理</h1>
          <p className="text-muted-foreground">维护角色档案与核心设定</p>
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
          <CardTitle>新建角色</CardTitle>
          <CardDescription>创建角色基础档案</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleCreate} className="space-y-4">
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">姓名</label>
                <Input
                  value={form.name || ''}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  required
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">角色类型</label>
                <Input
                  value={form.roleType || ''}
                  onChange={(e) => setForm({ ...form, roleType: e.target.value })}
                  placeholder="主角 / 反派 / 配角"
                />
              </div>
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">简介</label>
              <Textarea
                value={form.description || ''}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
                rows={3}
              />
            </div>
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">性格</label>
                <Input
                  value={form.personality || ''}
                  onChange={(e) => setForm({ ...form, personality: e.target.value })}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">动机</label>
                <Input
                  value={form.motivation || ''}
                  onChange={(e) => setForm({ ...form, motivation: e.target.value })}
                />
              </div>
            </div>
            <Button type="submit">创建角色</Button>
          </form>
        </CardContent>
      </Card>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold">角色列表</h2>
        {loading ? (
          <p className="text-muted-foreground">加载中……</p>
        ) : characters.length === 0 ? (
          <p className="text-muted-foreground">暂无角色</p>
        ) : (
          characters.map((c) => (
            <Card key={c.id} className="hover:shadow-md transition-shadow">
              <CardContent className="p-4 flex items-center justify-between">
                <div>
                  <h3 className="font-semibold">{c.name}</h3>
                  <p className="text-sm text-muted-foreground">
                    {c.roleType} · {c.description}
                  </p>
                </div>
                <div className="flex items-center gap-2">
                  <Button variant="outline" size="sm" asChild>
                    <Link href={`/characters/${c.id}?projectId=${projectId}`}>详情</Link>
                  </Button>
                  <Button
                    variant="ghost"
                    size="icon"
                    className="text-destructive hover:bg-destructive/10"
                    onClick={() => handleDelete(c.id!)}
                    title="删除角色"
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
