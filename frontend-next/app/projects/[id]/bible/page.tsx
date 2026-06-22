'use client';

import { useEffect, useState } from 'react';
import { useParams } from 'next/navigation';
import { listBible, createBibleEntry, updateBibleEntry } from '@/lib/api/bible';
import { BibleEntry } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Select } from '@/components/ui/select';
import { Badge } from '@/components/ui/badge';

const sectionTypes = [
  'core_setting',
  'world_rule',
  'cultivation_system',
  'style_rule',
  'forbidden_rule',
  'theme',
  'character_rule',
  'plot_rule',
];

export default function BiblePage() {
  const params = useParams();
  const projectId = Number(params.id);
  const [entries, setEntries] = useState<BibleEntry[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [form, setForm] = useState<Partial<BibleEntry>>({
    sectionType: 'core_setting',
    priority: 0,
    isLocked: false,
  });

  async function load() {
    try {
      setLoading(true);
      const data = await listBible(projectId);
      setEntries(data);
    } catch (e: any) {
      setError(e.message || '加载失败');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    if (projectId) load();
  }, [projectId]);

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    try {
      await createBibleEntry(projectId, form);
      setForm({ sectionType: 'core_setting', priority: 0, isLocked: false });
      await load();
    } catch (e: any) {
      setError(e.message || '创建失败');
    }
  }

  async function toggleLock(entry: BibleEntry) {
    try {
      await updateBibleEntry(entry.id, { isLocked: !entry.isLocked });
      await load();
    } catch (e: any) {
      setError(e.message || '更新失败');
    }
  }

  return (
    <div className="space-y-6 max-w-4xl">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">小说圣经</h1>
        <p className="text-muted-foreground">管理世界观、核心设定、文风与禁忌规则</p>
      </div>

      {error && (
        <div className="rounded-md border border-destructive/50 bg-destructive/10 p-4 text-sm text-destructive">
          {error}
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle>新增设定</CardTitle>
          <CardDescription>新增一条小说圣经条目</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleCreate} className="space-y-4">
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">类型</label>
                <Select
                  value={form.sectionType}
                  onChange={(e) => setForm({ ...form, sectionType: e.target.value })}
                >
                  {sectionTypes.map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </Select>
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">标题</label>
                <Input
                  value={form.title || ''}
                  onChange={(e) => setForm({ ...form, title: e.target.value })}
                  placeholder="例如：修炼体系"
                  required
                />
              </div>
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">内容</label>
              <Textarea
                value={form.content || ''}
                onChange={(e) => setForm({ ...form, content: e.target.value })}
                placeholder="填写详细设定内容……"
                rows={5}
                required
              />
            </div>
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">优先级</label>
                <Input
                  type="number"
                  value={form.priority || 0}
                  onChange={(e) => setForm({ ...form, priority: Number(e.target.value) })}
                />
              </div>
              <div className="flex items-center gap-2 pt-6">
                <input
                  id="isLocked"
                  type="checkbox"
                  checked={form.isLocked || false}
                  onChange={(e) => setForm({ ...form, isLocked: e.target.checked })}
                />
                <label htmlFor="isLocked" className="text-sm font-medium">
                  锁定（AI 不得修改）
                </label>
              </div>
            </div>
            <Button type="submit">添加设定</Button>
          </form>
        </CardContent>
      </Card>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold">设定列表</h2>
        {loading ? (
          <p className="text-muted-foreground">加载中……</p>
        ) : entries.length === 0 ? (
          <p className="text-muted-foreground">暂无设定</p>
        ) : (
          entries.map((e) => (
            <Card key={e.id}>
              <CardContent className="p-4 space-y-2">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <h3 className="font-semibold">{e.title}</h3>
                    <Badge variant="outline">{e.sectionType}</Badge>
                    {e.isLocked && <Badge variant="destructive">锁定</Badge>}
                  </div>
                  <Button variant="ghost" size="sm" onClick={() => toggleLock(e)}>
                    {e.isLocked ? '解锁' : '锁定'}
                  </Button>
                </div>
                <p className="text-sm text-muted-foreground whitespace-pre-wrap">{e.content}</p>
                <p className="text-xs text-muted-foreground">优先级: {e.priority}</p>
              </CardContent>
            </Card>
          ))
        )}
      </div>
    </div>
  );
}
