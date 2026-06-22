'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useParams } from 'next/navigation';
import { getChapter, updateChapter } from '@/lib/api/chapters';
import { Chapter } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { ArrowLeft, Save } from 'lucide-react';

export default function ChapterDetailPage() {
  const params = useParams();
  const id = Number(params.id);
  const [chapter, setChapter] = useState<Chapter | null>(null);
  const [form, setForm] = useState<Partial<Chapter>>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);

  useEffect(() => {
    async function load() {
      try {
        setLoading(true);
        const data = await getChapter(id);
        setChapter(data);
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
      setSuccess(false);
      const data = await updateChapter(id, {
        title: form.title,
        content: form.content,
        summary: form.summary,
        status: form.status,
      });
      setChapter(data);
      setForm(data);
      setSuccess(true);
      setError('');
    } catch (e: any) {
      setError(e.message || '保存失败');
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <p className="text-muted-foreground">加载中……</p>;
  if (error && !chapter) return <p className="text-destructive">{error}</p>;
  if (!chapter) return <p>章节不存在</p>;

  return (
    <div className="space-y-6 max-w-5xl">
      <div className="flex items-center gap-3">
        <Button variant="ghost" size="sm" asChild>
          <Link href={`/chapters?projectId=${chapter.projectId}`}>
            <ArrowLeft className="mr-1 h-4 w-4" />
            返回
          </Link>
        </Button>
        <h1 className="text-2xl font-bold tracking-tight">
          第 {chapter.chapterNo} 章 {chapter.title}
        </h1>
        <Badge variant="outline">{chapter.status}</Badge>
      </div>

      {error && (
        <div className="rounded-md border border-destructive/50 bg-destructive/10 p-4 text-sm text-destructive">
          {error}
        </div>
      )}
      {success && (
        <div className="rounded-md border border-green-600/50 bg-green-600/10 p-4 text-sm text-green-700">
          保存成功
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle>章节编辑</CardTitle>
          <CardDescription>编辑标题、摘要与正文</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="space-y-2">
            <label className="text-sm font-medium">标题</label>
            <Input
              value={form.title || ''}
              onChange={(e) => setForm({ ...form, title: e.target.value })}
            />
          </div>
          <div className="space-y-2">
            <label className="text-sm font-medium">摘要</label>
            <Textarea
              value={form.summary || ''}
              onChange={(e) => setForm({ ...form, summary: e.target.value })}
              placeholder="本章摘要，用于后续上下文包引用"
              rows={3}
            />
          </div>
          <div className="space-y-2">
            <label className="text-sm font-medium">正文</label>
            <Textarea
              value={form.content || ''}
              onChange={(e) => setForm({ ...form, content: e.target.value })}
              placeholder="在这里输入章节正文……"
              rows={20}
            />
            <p className="text-xs text-muted-foreground text-right">
              当前字数：{(form.content || '').length}
            </p>
          </div>
          <div className="space-y-2">
            <label className="text-sm font-medium">状态</label>
            <select
              className="flex h-9 w-full rounded-md border border-input bg-transparent px-3 py-1 text-sm shadow-sm"
              value={form.status || 'draft'}
              onChange={(e) => setForm({ ...form, status: e.target.value })}
            >
              <option value="draft">草稿</option>
              <option value="outline">大纲</option>
              <option value="reviewed">已审稿</option>
              <option value="revised">已修改</option>
              <option value="deai">去 AI 化</option>
              <option value="polished">润色</option>
              <option value="final">定稿</option>
            </select>
          </div>
          <Button onClick={handleSave} disabled={saving}>
            <Save className="mr-2 h-4 w-4" />
            {saving ? '保存中' : '保存章节'}
          </Button>
        </CardContent>
      </Card>
    </div>
  );
}
