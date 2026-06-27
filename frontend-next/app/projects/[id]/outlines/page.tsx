'use client';

import { useState, useEffect, useMemo } from 'react';
import { useParams } from 'next/navigation';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { generateOutline, listOutlines, OutlineDetail, OutlineGenerateResponse } from '@/lib/api/outlines';

const BEAT_COLORS: Record<string, string> = {
  catalyst: 'bg-blue-100 text-blue-800',
  rising_action: 'bg-emerald-100 text-emerald-800',
  midpoint: 'bg-purple-100 text-purple-800',
  all_is_lost: 'bg-red-100 text-red-800',
  dark_night: 'bg-orange-100 text-orange-800',
  finale: 'bg-pink-100 text-pink-800',
  fun_and_games: 'bg-teal-100 text-teal-800',
  bad_guys_close_in: 'bg-amber-100 text-amber-800',
};

const BEAT_LABELS: Record<string, string> = {
  catalyst: '开端',
  rising_action: '上升推进',
  midpoint: '中点转折',
  all_is_lost: '至暗时刻',
  dark_night: '低谷反弹',
  finale: '终局',
  fun_and_games: '换节奏',
  bad_guys_close_in: '反派逼近',
};
const beatLabel = (b?: string) => (b ? BEAT_LABELS[b] ?? b : '');

const STATUS_LABELS: Record<string, string> = {
  FINAL: '已定稿', DRAFT: '草稿', REVIEW: '审稿中', PENDING: '待审', ARCHIVED: '已归档',
};
const statusLabel = (s?: string) => (s ? STATUS_LABELS[s] ?? s : '');

/** 把可能为 JSON 数组字符串的字段渲染成要点列表;解析失败则原样显示。 */
function ArrayField({ label, value }: { label: string; value?: string }) {
  if (!value) return null;
  let items: string[] | null = null;
  try {
    const p = JSON.parse(value);
    if (Array.isArray(p)) items = p.map((x) => String(x));
  } catch {
    /* 不是 JSON 数组,按整段文本处理 */
  }
  return (
    <div className="space-y-1">
      <div className="text-xs font-semibold text-muted-foreground uppercase tracking-wide">{label}</div>
      {items ? (
        <ul className="list-disc pl-5 space-y-0.5 text-sm">
          {items.map((it, i) => (<li key={i}>{it}</li>))}
        </ul>
      ) : (
        <div className="text-sm leading-relaxed">{value}</div>
      )}
    </div>
  );
}

function Field({ label, value }: { label: string; value?: string }) {
  if (!value) return null;
  return (
    <div className="space-y-1">
      <div className="text-xs font-semibold text-muted-foreground uppercase tracking-wide">{label}</div>
      <div className="text-sm leading-relaxed">{value}</div>
    </div>
  );
}

export default function OutlinesPage() {
  const params = useParams();
  const projectId = String(params.id);
  const [outlines, setOutlines] = useState<OutlineDetail[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  // 生成表单(折叠在底部)
  const [genChapterNo, setGenChapterNo] = useState('1');
  const [genPremise, setGenPremise] = useState('');
  const [genLoading, setGenLoading] = useState(false);
  const [genResult, setGenResult] = useState<OutlineGenerateResponse | null>(null);
  const [genError, setGenError] = useState('');

  async function load() {
    setLoading(true); setError('');
    try {
      const data = await listOutlines(Number(projectId));
      data.sort((a, b) => a.chapterNo - b.chapterNo);
      setOutlines(data);
      setSelectedId((prev) => (prev && data.some((o) => o.id === prev) ? prev : (data[0]?.id ?? null)));
    } catch (e: any) {
      setError(e.message || '加载失败');
      setOutlines([]);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { load(); /* 首次进入自动加载项目8 */ }, []);

  const selected = useMemo(() => outlines.find((o) => o.id === selectedId) ?? null, [outlines, selectedId]);

  async function handleGenerate(e: React.FormEvent) {
    e.preventDefault();
    setGenLoading(true); setGenError(''); setGenResult(null);
    try {
      const data = await generateOutline(Number(projectId), Number(genChapterNo), genPremise);
      setGenResult(data);
      load(); // 生成后刷新列表
    } catch (e: any) {
      setGenError(e.message || '生成失败');
    } finally {
      setGenLoading(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex items-end justify-between gap-4 flex-wrap">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">大纲管理</h1>
          <p className="text-muted-foreground">浏览已生成大纲的详细内容(点击左侧章节查看详情)</p>
        </div>
        <Button onClick={load} disabled={loading} variant="outline">{loading ? '加载中...' : '刷新'}</Button>
      </div>

      {error && <Card className="border-destructive"><CardContent className="pt-6 text-destructive">{error}</CardContent></Card>}

      <div className="grid grid-cols-1 lg:grid-cols-[320px_1fr] gap-4">
        {/* 左:章节列表 */}
        <Card className="h-[70vh] flex flex-col">
          <CardHeader className="py-3">
            <CardTitle className="text-base flex items-center justify-between">
              大纲列表
              <Badge variant="secondary">{outlines.length} 条</Badge>
            </CardTitle>
          </CardHeader>
          <CardContent className="overflow-y-auto py-0 flex-1 min-h-0">
            {outlines.length === 0 && <div className="text-sm text-muted-foreground py-4">暂无大纲</div>}
            <div className="space-y-1">
              {outlines.map((o) => (
                <button
                  key={o.id}
                  onClick={() => setSelectedId(o.id)}
                  className={`w-full text-left px-3 py-2 rounded-md transition-colors ${o.id === selectedId ? 'bg-primary/10 ring-1 ring-primary/30' : 'hover:bg-muted'}`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-sm font-medium truncate">第{o.chapterNo}章 {o.title || '无题'}</span>
                    <span className="text-xs text-muted-foreground shrink-0">{o.overallScore?.toFixed(1)}</span>
                  </div>
                  <div className="mt-1">
                    <span className={`text-[10px] px-1.5 py-0.5 rounded ${BEAT_COLORS[o.storyBeat] || 'bg-gray-100 text-gray-700'}`}>{beatLabel(o.storyBeat)}</span>
                  </div>
                </button>
              ))}
            </div>
          </CardContent>
        </Card>

        {/* 右:详情 */}
        <Card className="h-[70vh] flex flex-col">
          <CardHeader className="py-3">
            <CardTitle className="text-base flex items-center gap-2 flex-wrap">
              {selected ? (
                <>
                  <span>第{selected.chapterNo}章 {selected.title || '无题'}</span>
                  <span className={`text-[11px] px-2 py-0.5 rounded ${BEAT_COLORS[selected.storyBeat] || 'bg-gray-100'}`}>{beatLabel(selected.storyBeat)}</span>
                  <Badge variant="secondary">评分 {selected.overallScore?.toFixed(1)}</Badge>
                  <Badge variant="outline">{statusLabel(selected.status)}</Badge>
                </>
              ) : '大纲详情'}
            </CardTitle>
          </CardHeader>
          <CardContent className="overflow-y-auto py-0 flex-1 min-h-0">
            {!selected ? (
              <div className="text-sm text-muted-foreground py-4">点击左侧章节查看详情</div>
            ) : (
              <div className="space-y-4">
                <Field label="摘要" value={selected.summary} />
                <Field label="章末钩子" value={selected.chapterHook} />
                <ArrayField label="关键事件" value={selected.keyEvents} />
                <ArrayField label="张力节点" value={selected.tensionPoints} />
                <Field label="力量/境界进展" value={selected.powerProgression} />
                <Field label="伏笔(埋/收)" value={selected.foreshadowingField} />
                <Field label="章节目标与赌注" value={selected.chapterGoal} />
                <Field label="阅读回报链" value={selected.payoffDesign} />
                <Field label="情绪曲线" value={selected.emotionalArc} />
                <ArrayField label="出场角色" value={selected.charactersInvolved} />
                <div className="grid grid-cols-2 gap-4">
                  <Field label="地点" value={selected.location} />
                  <Field label="氛围" value={selected.mood} />
                </div>
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      {/* 生成新大纲(折叠) */}
      <details className="group">
        <summary className="cursor-pointer text-sm font-medium text-muted-foreground hover:text-foreground">生成新大纲(展开)</summary>
        <Card className="mt-2">
          <CardHeader><CardTitle className="text-base">生成大纲</CardTitle><CardDescription>多候选赛马生成单章大纲并审查(2-5分钟)</CardDescription></CardHeader>
          <CardContent>
            <form onSubmit={handleGenerate} className="space-y-4">
              <div className="grid grid-cols-2 gap-4">
                <div className="space-y-2">
                  <label className="text-sm font-medium">章节号</label>
                  <Input value={genChapterNo} onChange={(e) => setGenChapterNo(e.target.value)} />
                </div>
              </div>
              <div className="space-y-2">
                <label className="text-sm font-medium">故事设定 (premise,可选)</label>
                <Textarea value={genPremise} onChange={(e) => setGenPremise(e.target.value)} rows={2} />
              </div>
              <Button type="submit" disabled={genLoading}>{genLoading ? '赛马生成中...' : '生成大纲'}</Button>
            </form>
            {genError && <div className="pt-3 text-sm text-destructive">{genError}</div>}
            {genResult && (
              <div className="pt-3 text-sm">
                <Badge variant={genResult.status === 'success' ? 'default' : 'destructive'}>{genResult.status}</Badge>
                {genResult.score !== undefined && <Badge variant="secondary" className="ml-2">评分 {genResult.score}</Badge>}
                {genResult.title && <span className="ml-2 font-medium">{genResult.title}</span>}
                {genResult.message && <div className="mt-1 text-muted-foreground">{genResult.message}</div>}
              </div>
            )}
          </CardContent>
        </Card>
      </details>
    </div>
  );
}
