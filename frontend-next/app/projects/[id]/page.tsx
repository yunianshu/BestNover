'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useParams } from 'next/navigation';
import { getProject, updateProject } from '@/lib/api/projects';
import { Project } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { BookOpen, Users, Feather, CheckSquare, Sparkles } from 'lucide-react';

export default function ProjectDetailPage() {
  const params = useParams();
  const id = Number(params.id);
  const [project, setProject] = useState<Project | null>(null);
  const [form, setForm] = useState<Partial<Project>>({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    async function load() {
      try {
        setLoading(true);
        const data = await getProject(id);
        setProject(data);
        setForm(data);
      } catch (e: any) {
        setError(e.message || '加载失败');
      } finally {
        setLoading(false);
      }
    }
    if (id) load();
  }, [id]);

  async function handleSave() {
    try {
      setSaving(true);
      const data = await updateProject(id, form);
      setProject(data);
      setError('');
    } catch (e: any) {
      setError(e.message || '保存失败');
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <p className="text-muted-foreground">加载中……</p>;
  if (error) return <p className="text-destructive">{error}</p>;
  if (!project) return <p>项目不存在</p>;

  const links = [
    { href: `/projects/${id}/bible`, label: '小说圣经', icon: BookOpen },
    { href: `/chapters?projectId=${id}`, label: '章节管理', icon: BookOpen },
    { href: `/characters?projectId=${id}`, label: '角色档案', icon: Users },
    { href: `/foreshadowings?projectId=${id}`, label: '伏笔管理', icon: Feather },
    { href: `/tasks?projectId=${id}`, label: '任务中心', icon: CheckSquare },
    { href: `/writing-studio?projectId=${id}`, label: '写作间', icon: Sparkles },
  ];

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">{project.name}</h1>
          <p className="text-muted-foreground flex items-center gap-2">
            <Badge variant="secondary">{project.status}</Badge>
            <span>{project.genre}</span>
          </p>
        </div>
        <Button onClick={handleSave} disabled={saving}>
          {saving ? '保存中' : '保存'}
        </Button>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>项目信息</CardTitle>
          <CardDescription>编辑项目基础设定</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            <div className="space-y-2">
              <label className="text-sm font-medium">名称</label>
              <Input
                value={form.name || ''}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
              />
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">题材</label>
              <Input
                value={form.genre || ''}
                onChange={(e) => setForm({ ...form, genre: e.target.value })}
              />
            </div>
          </div>
          <div className="space-y-2">
            <label className="text-sm font-medium">目标字数</label>
            <Input
              type="number"
              value={form.targetWords || ''}
              onChange={(e) => setForm({ ...form, targetWords: Number(e.target.value) })}
            />
          </div>
          <div className="space-y-2">
            <label className="text-sm font-medium">风格描述</label>
            <Textarea
              value={form.style || ''}
              onChange={(e) => setForm({ ...form, style: e.target.value })}
            />
          </div>
        </CardContent>
      </Card>

      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
        {links.map((l) => {
          const Icon = l.icon;
          return (
            <Card key={l.href} className="hover:shadow-md transition-shadow">
              <CardContent className="p-4">
                <Link href={l.href} className="flex items-center gap-3 font-medium">
                  <Icon className="h-5 w-5 text-primary" />
                  {l.label}
                </Link>
              </CardContent>
            </Card>
          );
        })}
      </div>
    </div>
  );
}
