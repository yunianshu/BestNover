'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useParams } from 'next/navigation';
import { getCharacter, updateCharacter, listCharacterStates, createCharacterState } from '@/lib/api/characters';
import { Character, CharacterState } from '@/lib/types';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { ArrowLeft, Save, Plus } from 'lucide-react';

export default function CharacterDetailPage() {
  const params = useParams();
  const id = Number(params.id);
  const [character, setCharacter] = useState<Character | null>(null);
  const [form, setForm] = useState<Partial<Character>>({});
  const [states, setStates] = useState<CharacterState[]>([]);
  const [stateForm, setStateForm] = useState<Partial<CharacterState>>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    async function load() {
      try {
        setLoading(true);
        const [c, s] = await Promise.all([getCharacter(id), listCharacterStates(id)]);
        setCharacter(c);
        setForm(c);
        setStates(s);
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
      const data = await updateCharacter(id, form);
      setCharacter(data);
      setForm(data);
      setError('');
    } catch (e: any) {
      setError(e.message || '保存失败');
    } finally {
      setSaving(false);
    }
  }

  async function handleAddState(e: React.FormEvent) {
    e.preventDefault();
    try {
      await createCharacterState(id, stateForm);
      setStateForm({});
      const s = await listCharacterStates(id);
      setStates(s);
    } catch (e: any) {
      setError(e.message || '保存状态失败');
    }
  }

  if (loading) return <p className="text-muted-foreground">加载中……</p>;
  if (error && !character) return <p className="text-destructive">{error}</p>;
  if (!character) return <p>角色不存在</p>;

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex items-center gap-3">
        <Button variant="ghost" size="sm" asChild>
          <Link href={`/characters?projectId=${character.projectId}`}>
            <ArrowLeft className="mr-1 h-4 w-4" />
            返回
          </Link>
        </Button>
        <h1 className="text-2xl font-bold tracking-tight">{character.name}</h1>
      </div>

      {error && (
        <div className="rounded-md border border-destructive/50 bg-destructive/10 p-4 text-sm text-destructive">
          {error}
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle>角色档案</CardTitle>
          <CardDescription>编辑角色核心设定</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            <div className="space-y-2">
              <label className="text-sm font-medium">姓名</label>
              <Input value={form.name || ''} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">别名</label>
              <Input value={form.alias || ''} onChange={(e) => setForm({ ...form, alias: e.target.value })} />
            </div>
          </div>
          <div className="grid gap-4 md:grid-cols-2">
            <div className="space-y-2">
              <label className="text-sm font-medium">类型</label>
              <Input value={form.roleType || ''} onChange={(e) => setForm({ ...form, roleType: e.target.value })} />
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">语言风格</label>
              <Input value={form.speechStyle || ''} onChange={(e) => setForm({ ...form, speechStyle: e.target.value })} />
            </div>
          </div>
          <div className="space-y-2">
            <label className="text-sm font-medium">简介</label>
            <Textarea value={form.description || ''} onChange={(e) => setForm({ ...form, description: e.target.value })} rows={3} />
          </div>
          <div className="grid gap-4 md:grid-cols-2">
            <div className="space-y-2">
              <label className="text-sm font-medium">性格</label>
              <Textarea value={form.personality || ''} onChange={(e) => setForm({ ...form, personality: e.target.value })} rows={2} />
            </div>
            <div className="space-y-2">
              <label className="text-sm font-medium">动机</label>
              <Textarea value={form.motivation || ''} onChange={(e) => setForm({ ...form, motivation: e.target.value })} rows={2} />
            </div>
          </div>
          <div className="space-y-2">
            <label className="text-sm font-medium">秘密 / 禁忌变更</label>
            <Textarea value={form.secrets || ''} onChange={(e) => setForm({ ...form, secrets: e.target.value })} rows={2} />
          </div>
          <Button onClick={handleSave} disabled={saving}>
            <Save className="mr-2 h-4 w-4" />
            {saving ? '保存中' : '保存档案'}
          </Button>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>角色状态</CardTitle>
          <CardDescription>记录角色在某一章节的状态</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <form onSubmit={handleAddState} className="space-y-3 border rounded-lg p-4">
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">章节号</label>
                <Input
                  type="number"
                  value={stateForm.chapterNo || ''}
                  onChange={(e) => setStateForm({ ...stateForm, chapterNo: Number(e.target.value) })}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">当前位置</label>
                <Input
                  value={stateForm.currentLocation || ''}
                  onChange={(e) => setStateForm({ ...stateForm, currentLocation: e.target.value })}
                />
              </div>
            </div>
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">身体状态</label>
                <Textarea
                  value={stateForm.physicalState || ''}
                  onChange={(e) => setStateForm({ ...stateForm, physicalState: e.target.value })}
                  rows={2}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">心理状态</label>
                <Textarea
                  value={stateForm.mentalState || ''}
                  onChange={(e) => setStateForm({ ...stateForm, mentalState: e.target.value })}
                  rows={2}
                />
              </div>
            </div>
            <div className="grid gap-4 md:grid-cols-2">
              <div className="space-y-2">
                <label className="text-sm font-medium">已知信息</label>
                <Textarea
                  value={stateForm.knownInformation || ''}
                  onChange={(e) => setStateForm({ ...stateForm, knownInformation: e.target.value })}
                  rows={2}
                />
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">未知信息</label>
                <Textarea
                  value={stateForm.unknownInformation || ''}
                  onChange={(e) => setStateForm({ ...stateForm, unknownInformation: e.target.value })}
                  rows={2}
                />
              </div>
            </div>
            <Button type="submit" variant="secondary">
              <Plus className="mr-2 h-4 w-4" />
              添加状态
            </Button>
          </form>

          <div className="space-y-3">
            {states.length === 0 ? (
              <p className="text-sm text-muted-foreground">暂无状态记录</p>
            ) : (
              states.map((s) => (
                <div key={s.id} className="rounded-lg border p-3">
                  <p className="text-sm font-medium">第 {s.chapterNo} 章</p>
                  <p className="text-sm text-muted-foreground">位置：{s.currentLocation || '-'}</p>
                  <p className="text-sm text-muted-foreground">身体：{s.physicalState || '-'}</p>
                  <p className="text-sm text-muted-foreground">心理：{s.mentalState || '-'}</p>
                </div>
              ))
            )}
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
