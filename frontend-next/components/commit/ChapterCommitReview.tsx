'use client';

import { useState } from 'react';
import dynamic from 'next/dynamic';
import { Check, X, RotateCcw, FileJson } from 'lucide-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';
import type { ChapterCommitJson } from '@/lib/types';

const MonacoEditor = dynamic(() => import('@monaco-editor/react'), { ssr: false });

interface ChapterCommitReviewProps {
  commit: ChapterCommitJson;
  onApply?: (commit: ChapterCommitJson) => void;
  onReject?: () => void;
  onReExtract?: () => void;
  className?: string;
}

function Section({
  title,
  children,
}: {
  title: string;
  children: React.ReactNode;
}) {
  return (
    <div className="space-y-2">
      <h4 className="text-sm font-semibold text-muted-foreground">{title}</h4>
      {children}
    </div>
  );
}

export function ChapterCommitReview({
  commit,
  onApply,
  onReject,
  onReExtract,
  className,
}: ChapterCommitReviewProps) {
  const [raw, setRaw] = useState(JSON.stringify(commit, null, 2));
  const [editing, setEditing] = useState(false);
  const [parsed, setParsed] = useState<ChapterCommitJson>(commit);

  const handleApply = () => {
    if (editing) {
      try {
        const updated = JSON.parse(raw) as ChapterCommitJson;
        setParsed(updated);
        onApply?.(updated);
      } catch {
        alert('JSON 格式错误，请修正后再应用');
        return;
      }
    } else {
      onApply?.(parsed);
    }
  };

  return (
    <Card className={cn('h-full overflow-hidden', className)}>
      <CardHeader className="pb-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <FileJson className="h-5 w-5 text-primary" />
            <CardTitle>Chapter Commit 审核</CardTitle>
          </div>
          <div className="flex gap-2">
            <Button size="sm" variant="outline" onClick={() => setEditing(!editing)}>
              {editing ? '退出编辑' : '编辑 JSON'}
            </Button>
            {onReExtract && (
              <Button size="sm" variant="secondary" onClick={onReExtract}>
                <RotateCcw className="mr-1 h-3 w-3" />
                重新抽取
              </Button>
            )}
          </div>
        </div>
      </CardHeader>
      <CardContent className="space-y-5">
        <Section title="本章摘要">
          <p className="text-sm">{parsed.summary || '（无摘要）'}</p>
        </Section>

        <Section title="事件更新">
          {parsed.events && parsed.events.length > 0 ? (
            <ul className="space-y-2">
              {parsed.events.map((e, i) => (
                <li key={i} className="rounded-md border bg-muted/50 p-2 text-sm">
                  <div className="font-medium">{e.title || '未命名事件'}</div>
                  <div className="text-xs text-muted-foreground">
                    {e.location} {e.eventTime}
                  </div>
                  <div className="mt-1">{e.description}</div>
                  {e.consequence && (
                    <div className="mt-1 text-xs">影响：{e.consequence}</div>
                  )}
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-sm text-muted-foreground">无事件更新</p>
          )}
        </Section>

        <Section title="角色状态更新">
          {parsed.characterStateUpdates && parsed.characterStateUpdates.length > 0 ? (
            <div className="grid gap-2">
              {parsed.characterStateUpdates.map((c, i) => (
                <div key={i} className="rounded-md border p-2 text-sm">
                  <Badge variant="secondary" className="mb-1">
                    {c.characterName}
                  </Badge>
                  <div className="grid grid-cols-2 gap-x-4 gap-y-1 text-xs text-muted-foreground">
                    {c.currentLocation && <div>位置：{c.currentLocation}</div>}
                    {c.physicalState && <div>身体：{c.physicalState}</div>}
                    {c.mentalState && <div>心理：{c.mentalState}</div>}
                    {c.currentGoal && <div>目标：{c.currentGoal}</div>}
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-sm text-muted-foreground">无角色状态更新</p>
          )}
        </Section>

        <Section title="伏笔状态更新">
          {parsed.foreshadowingUpdates && parsed.foreshadowingUpdates.length > 0 ? (
            <div className="flex flex-wrap gap-2">
              {parsed.foreshadowingUpdates.map((f, i) => (
                <Badge key={i} variant="outline">
                  {f.code} → {f.status}
                </Badge>
              ))}
            </div>
          ) : (
            <p className="text-sm text-muted-foreground">无伏笔更新</p>
          )}
        </Section>

        <Section title="新增任务">
          {parsed.newTasks && parsed.newTasks.length > 0 ? (
            <ul className="space-y-1">
              {parsed.newTasks.map((t, i) => (
                <li key={i} className="text-sm">
                  • {t.title}（{t.taskType} / {t.priority}）
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-sm text-muted-foreground">无新增任务</p>
          )}
        </Section>

        <Section title="连续性风险">
          {parsed.continuityRisks && parsed.continuityRisks.length > 0 ? (
            <div className="space-y-2">
              {parsed.continuityRisks.map((r, i) => (
                <div key={i} className="rounded-md border border-destructive/30 bg-destructive/5 p-2 text-sm">
                  <div className="font-medium">
                    {r.type} <span className="text-xs">({r.severity})</span>
                  </div>
                  <div>{r.description}</div>
                  <div className="text-xs text-muted-foreground">建议：{r.suggestion}</div>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-sm text-muted-foreground">无风险</p>
          )}
        </Section>

        <div className="space-y-2">
          <h4 className="text-sm font-semibold text-muted-foreground">原始 JSON</h4>
          {editing ? (
            <div className="rounded-md border">
              <MonacoEditor
                height={240}
                defaultLanguage="json"
                value={raw}
                onChange={(v) => setRaw(v || '')}
                options={{ minimap: { enabled: false }, automaticLayout: true }}
              />
            </div>
          ) : (
            <pre className="max-h-[240px] overflow-auto rounded-md bg-muted p-3 text-xs">
              {raw}
            </pre>
          )}
        </div>

        <div className="flex gap-2 pt-2">
          <Button onClick={handleApply}>
            <Check className="mr-1 h-4 w-4" />
            确认应用
          </Button>
          {onReject && (
            <Button variant="destructive" onClick={onReject}>
              <X className="mr-1 h-4 w-4" />
              拒绝
            </Button>
          )}
        </div>
      </CardContent>
    </Card>
  );
}
