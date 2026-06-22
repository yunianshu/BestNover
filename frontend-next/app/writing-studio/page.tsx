'use client';

import { Suspense, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'next/navigation';
import { Wand2, Save, GitCommit, CheckCircle, AlertTriangle, Sparkles, FileSearch } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Select } from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { ChapterEditor } from '@/components/editor/ChapterEditor';
import { AiCopilotPanel } from '@/components/ai/AiCopilotPanel';
import { StreamingTaskSteps } from '@/components/ai/StreamingTaskSteps';
import { ContextPackPreview } from '@/components/ai/ContextPackPreview';
import { QualityIssueCard } from '@/components/review/QualityIssueCard';
import { AiFlavorIssueCard } from '@/components/review/AiFlavorIssueCard';
import { ChapterCommitReview } from '@/components/commit/ChapterCommitReview';
import { useAiStream } from '@/lib/ai/useAiStream';
import { listProjects } from '@/lib/api/projects';
import { listTasks } from '@/lib/api/tasks';
import { listChapters, getChapter, createChapterVersion, updateChapter } from '@/lib/api/chapters';
import {
  createContextPack,
  getContextPack,
  writeChapter,
  extractCommit,
  getCommit,
  applyCommit,
  createQualityReview,
  listQualityReviews,
  createDeAiReview,
  listDeAiReviews,
} from '@/lib/api/ai';
import type {
  Project,
  Task,
  Chapter,
  ContextPack,
  ChapterCommit,
  ChapterCommitJson,
  QualityReview,
  AiFlavorReview,
} from '@/lib/types';
import type { CopilotMessage } from '@/components/ai/AiCopilotPanel';

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

function WritingStudioPage() {
  const searchParams = useSearchParams();
  const urlProjectId = searchParams.get('projectId') || '';

  const [projects, setProjects] = useState<Project[]>([]);
  const [tasks, setTasks] = useState<Task[]>([]);
  const [chapters, setChapters] = useState<Chapter[]>([]);
  const [selectedProjectId, setSelectedProjectId] = useState<string>(urlProjectId);
  const [selectedTaskId, setSelectedTaskId] = useState<string>('');
  const [chapterNo, setChapterNo] = useState<string>('');

  const [contextPack, setContextPack] = useState<ContextPack | null>(null);
  const [loadingContextPack, setLoadingContextPack] = useState(false);

  const [plan, setPlan] = useState('');
  const [content, setContent] = useState('');
  const [chapterId, setChapterId] = useState<number | null>(null);
  const [versionId, setVersionId] = useState<number | null>(null);

  const [commit, setCommit] = useState<ChapterCommit | null>(null);
  const [qualityReview, setQualityReview] = useState<QualityReview | null>(null);
  const [deaiReview, setDeaiReview] = useState<AiFlavorReview | null>(null);

  const [activeTab, setActiveTab] = useState('editor');
  const [busy, setBusy] = useState<Record<string, boolean>>({});
  const [messages, setMessages] = useState<CopilotMessage[]>([]);

  const {
    steps,
    outputs,
    status: streamStatus,
    error: streamError,
    startStream,
    addStep,
    clear: clearStream,
  } = useAiStream();

  useEffect(() => {
    listProjects()
      .then(setProjects)
      .catch(() => setProjects([]));
  }, []);

  useEffect(() => {
    const pid = selectedProjectId ? Number(selectedProjectId) : null;
    if (!pid) {
      setTasks([]);
      setChapters([]);
      return;
    }
    listTasks(pid)
      .then((data) => {
        setTasks(data);
        if (data.length > 0 && !selectedTaskId) {
          const first = data[0];
          setSelectedTaskId(String(first.id));
          if (first.relatedChapterNo) {
            setChapterNo(String(first.relatedChapterNo));
          }
        }
      })
      .catch(() => setTasks([]));
    listChapters(pid).then(setChapters).catch(() => setChapters([]));
  }, [selectedProjectId, selectedTaskId]);

  useEffect(() => {
    const tid = selectedTaskId ? Number(selectedTaskId) : null;
    const task = tasks.find((t) => t.id === tid);
    if (task?.relatedChapterNo) {
      setChapterNo(String(task.relatedChapterNo));
    }
  }, [selectedTaskId, tasks]);

  useEffect(() => {
    if (outputs.chapter_content) {
      setContent(outputs.chapter_content);
    }
    if (outputs.chapter_plan) {
      setPlan(outputs.chapter_plan);
    }
  }, [outputs.chapter_content, outputs.chapter_plan]);

  const projectOptions = useMemo(
    () => projects.map((p) => ({ value: String(p.id), label: p.name })),
    [projects]
  );

  const taskOptions = useMemo(
    () => tasks.map((t) => ({ value: String(t.id), label: `${t.title} (#${t.relatedChapterNo || '-'})` })),
    [tasks]
  );

  const selectedProject = useMemo(
    () => projects.find((p) => String(p.id) === selectedProjectId),
    [projects, selectedProjectId]
  );

  const selectedTask = useMemo(
    () => tasks.find((t) => String(t.id) === selectedTaskId),
    [tasks, selectedTaskId]
  );

  const addMessage = (role: CopilotMessage['role'], content: string) => {
    setMessages((prev) => [
      ...prev,
      { id: `${Date.now()}-${Math.random().toString(36).slice(2, 9)}`, role, content },
    ]);
  };

  const setBusyKey = (key: string, value: boolean) => {
    setBusy((prev) => ({ ...prev, [key]: value }));
  };

  const handleGenerateContextPack = async () => {
    const pid = selectedProjectId ? Number(selectedProjectId) : null;
    const tid = selectedTaskId ? Number(selectedTaskId) : null;
    const cno = chapterNo ? Number(chapterNo) : null;
    if (!pid || !tid || !cno) {
      addMessage('assistant', '请先在左侧选择项目、任务，并填写章节号。');
      return;
    }
    setBusyKey('contextPack', true);
    clearStream();
    addStep({ type: 'step', status: 'running', message: '正在读取小说圣经……' });
    try {
      const res = await createContextPack(pid, { taskId: tid, chapterNo: cno });
      const pack = await getContextPack(res.contextPackId);
      setContextPack(pack);
      addStep({ type: 'step', status: 'success', message: '上下文包生成完成' });
      addStep({ type: 'done', status: 'success', message: `已装配 ${pack.tokenEstimate || 0} tokens` });
      addMessage('assistant', `上下文包 #${pack.id} 已生成，包含 ${pack.items?.length || 0} 个来源。`);
      setActiveTab('context');
    } catch (e) {
      addStep({ type: 'error', message: '上下文包生成失败' });
      addMessage('assistant', `生成上下文包失败：${e instanceof Error ? e.message : String(e)}`);
    } finally {
      setBusyKey('contextPack', false);
    }
  };

  const handleGenerateChapter = async () => {
    const pid = selectedProjectId ? Number(selectedProjectId) : null;
    const cno = chapterNo ? Number(chapterNo) : null;
    if (!pid || !contextPack || !cno) {
      addMessage('assistant', '请先生成上下文包。');
      return;
    }
    setBusyKey('writeChapter', true);
    clearStream();
    try {
      const res = await writeChapter(pid, {
        contextPackId: contextPack.id,
        chapterNo: cno,
        mode: 'draft',
      });
      setChapterId(res.chapterId);
      setVersionId(res.versionId);

      if (res.jobId) {
        startStream(res.jobId);
      } else {
        simulateWriteSteps();
      }
      await sleep(2000);

      const chapter = await getChapter(res.chapterId);
      setContent(chapter.content || '');
      if (!plan) {
        setPlan(`第 ${cno} 章章节计划（待补充）`);
      }
      addMessage('assistant', `第 ${cno} 章初稿已生成，版本 #${res.versionId}。`);
      setActiveTab('editor');
    } catch (e) {
      addStep({ type: 'error', message: '生成章节失败' });
      addMessage('assistant', `生成章节失败：${e instanceof Error ? e.message : String(e)}`);
    } finally {
      setBusyKey('writeChapter', false);
    }
  };

  const simulateWriteSteps = () => {
    const msgs = [
      '正在读取上下文包……',
      '正在生成章节计划……',
      '正在写正文……',
      '正在保存章节版本……',
    ];
    msgs.forEach((m, i) => {
      setTimeout(() => addStep({ type: 'step', status: i === msgs.length - 1 ? 'success' : 'running', message: m }), i * 300);
    });
    setTimeout(() => addStep({ type: 'done', status: 'success', message: '章节初稿生成完成' }), msgs.length * 300 + 200);
  };

  const handleSaveVersion = async () => {
    if (!chapterId) {
      addMessage('assistant', '没有可保存的章节，请先生成正文。');
      return;
    }
    setBusyKey('saveVersion', true);
    try {
      let version;
      try {
        version = await createChapterVersion(chapterId, {
          content,
          versionType: 'draft',
          changeSummary: '写作室手动保存',
        });
      } catch {
        const chapter = await updateChapter(chapterId, { content });
        version = { id: chapter.id, versionType: 'chapter' };
      }
      setVersionId(version.id);
      addMessage('assistant', `版本已保存为 #${version.id}（${version.versionType}）。`);
    } catch (e) {
      addMessage('assistant', `保存版本失败：${e instanceof Error ? e.message : String(e)}`);
    } finally {
      setBusyKey('saveVersion', false);
    }
  };

  const handleExtractCommit = async () => {
    const pid = selectedProjectId ? Number(selectedProjectId) : null;
    if (!pid || !chapterId || !versionId) {
      addMessage('assistant', '请先生成章节并保存版本。');
      return;
    }
    setBusyKey('extractCommit', true);
    clearStream();
    addStep({ type: 'step', status: 'running', message: '正在提取 Chapter Commit……' });
    try {
      const res = await extractCommit(pid, { chapterId, versionId });
      let c: ChapterCommit | null = null;
      try {
        c = await getCommit(res.commitId);
      } catch {
        c = {
          id: res.commitId,
          projectId: pid,
          chapterId,
          versionId,
          commitJson: {
            chapterNo: Number(chapterNo),
            title: `第 ${chapterNo} 章`,
            summary: '（Commit 详情需要后端提供 getCommit 接口）',
          },
          status: res.status,
        };
      }
      setCommit(c);
      addStep({ type: 'done', status: 'success', message: 'Chapter Commit 提取完成' });
      addMessage('assistant', `已提取 Chapter Commit #${res.commitId}，请审核后再应用。`);
      setActiveTab('commit');
    } catch (e) {
      addStep({ type: 'error', message: '提取失败' });
      addMessage('assistant', `提取失败：${e instanceof Error ? e.message : String(e)}`);
    } finally {
      setBusyKey('extractCommit', false);
    }
  };

  const handleApplyCommit = async (json: ChapterCommitJson) => {
    const pid = selectedProjectId ? Number(selectedProjectId) : null;
    if (!pid || !commit) return;
    setBusyKey('applyCommit', true);
    try {
      const res = await applyCommit(pid, { commitId: commit.id });
      setCommit((prev) => (prev ? { ...prev, status: 'applied' } : prev));
      addMessage(
        'assistant',
        `已应用 Chapter Commit：更新角色状态 ${res.updated.characterStates} 条、伏笔 ${res.updated.foreshadowings} 条、任务 ${res.updated.tasks} 条、摘要 ${res.updated.summaries} 条。`
      );
    } catch (e) {
      addMessage('assistant', `应用失败：${e instanceof Error ? e.message : String(e)}`);
    } finally {
      setBusyKey('applyCommit', false);
    }
  };

  const handleQualityReview = async () => {
    if (!chapterId || !versionId) {
      addMessage('assistant', '请先生成章节。');
      return;
    }
    setBusyKey('qualityReview', true);
    clearStream();
    addStep({ type: 'step', status: 'running', message: '正在进行质量审稿……' });
    try {
      await createQualityReview(chapterId, { versionId, reviewMode: 'basic' });
      const reviews = await listQualityReviews(chapterId);
      const latest = reviews[reviews.length - 1] || null;
      setQualityReview(latest);
      addStep({ type: 'done', status: 'success', message: `质量审稿完成，评分 ${latest?.score ?? '-'}` });
      addMessage('assistant', `质量审稿完成，评分 ${latest?.score ?? '-'}，发现 ${latest?.issues?.length ?? 0} 个问题。`);
      setActiveTab('quality');
    } catch (e) {
      addStep({ type: 'error', message: '质量审稿失败' });
      addMessage('assistant', `质量审稿失败：${e instanceof Error ? e.message : String(e)}`);
    } finally {
      setBusyKey('qualityReview', false);
    }
  };

  const handleDeAiReview = async () => {
    if (!chapterId || !versionId) {
      addMessage('assistant', '请先生成章节。');
      return;
    }
    setBusyKey('deaiReview', true);
    clearStream();
    addStep({ type: 'step', status: 'running', message: '正在进行去 AI 化检测……' });
    try {
      await createDeAiReview(chapterId, { versionId, reviewMode: 'basic' });
      const reviews = await listDeAiReviews(chapterId);
      const latest = reviews[reviews.length - 1] || null;
      setDeaiReview(latest);
      addStep({ type: 'done', status: 'success', message: `去 AI 化检测完成，评分 ${latest?.aiFlavorScore ?? '-'}` });
      addMessage('assistant', `去 AI 化检测完成，AI 味评分 ${latest?.aiFlavorScore ?? '-'}，发现 ${latest?.issues?.length ?? 0} 个问题。`);
      setActiveTab('deai');
    } catch (e) {
      addStep({ type: 'error', message: '去 AI 化检测失败' });
      addMessage('assistant', `去 AI 化检测失败：${e instanceof Error ? e.message : String(e)}`);
    } finally {
      setBusyKey('deaiReview', false);
    }
  };

  const handleCopilotSend = (text: string) => {
    addMessage('user', text);
    const lower = text.toLowerCase();
    if (lower.includes('上下文') || lower.includes('context')) {
      handleGenerateContextPack();
    } else if (lower.includes('写') || lower.includes('生成章节')) {
      handleGenerateChapter();
    } else if (lower.includes('质量')) {
      handleQualityReview();
    } else if (lower.includes('ai 味') || lower.includes('去ai') || lower.includes('去 ai')) {
      handleDeAiReview();
    } else if (lower.includes('commit')) {
      handleExtractCommit();
    } else {
      setTimeout(() => {
        addMessage(
          'assistant',
          '我收到了你的问题。当前 MVP 阶段你可以直接让我“生成上下文包”、“生成章节”、“质量检查”、“去 AI 化检查”或“提取 Commit”。'
        );
      }, 300);
    }
  };

  return (
    <div className="flex h-full flex-col">
      <header className="flex h-14 items-center justify-between border-b px-6">
        <h1 className="text-lg font-semibold">AI Writing Studio</h1>
        <div className="flex items-center gap-2 text-sm text-muted-foreground">
          <span>项目：</span>
          <Badge variant="outline">{selectedProject?.name || '未选择'}</Badge>
          <span className="ml-2">任务：</span>
          <Badge variant="outline">{selectedTask?.title || '未选择'}</Badge>
          <span className="ml-2">章节：</span>
          <Badge variant="outline">{chapterNo || '-'}</Badge>
        </div>
      </header>

      <div className="flex flex-1 overflow-hidden">
        {/* Left sidebar */}
        <div className="w-72 overflow-y-auto border-r bg-card p-4">
          <div className="space-y-4">
            <div className="space-y-1.5">
              <label className="text-sm font-medium">选择项目</label>
              <Select
                placeholder="选择项目"
                options={projectOptions}
                value={selectedProjectId}
                onChange={(e) => {
                  setSelectedProjectId(e.target.value);
                  setSelectedTaskId('');
                  setContextPack(null);
                }}
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-sm font-medium">选择任务</label>
              <Select
                placeholder="选择写作任务"
                options={taskOptions}
                value={selectedTaskId}
                onChange={(e) => setSelectedTaskId(e.target.value)}
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-sm font-medium">章节号</label>
              <input
                type="number"
                value={chapterNo}
                onChange={(e) => setChapterNo(e.target.value)}
                className="flex h-9 w-full rounded-md border border-input bg-background px-3 py-1 text-sm shadow-sm"
                placeholder="如 128"
              />
            </div>

            <Button
              className="w-full"
              onClick={handleGenerateContextPack}
              disabled={busy.contextPack}
            >
              <FileSearch className="mr-2 h-4 w-4" />
              生成上下文包
            </Button>

            {contextPack && (
              <Card>
                <CardHeader className="pb-2">
                  <CardTitle className="text-sm">上下文包 #{contextPack.id}</CardTitle>
                </CardHeader>
                <CardContent className="space-y-1 text-sm">
                  <div className="flex justify-between">
                    <span className="text-muted-foreground">状态</span>
                    <Badge variant="outline">{contextPack.status}</Badge>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted-foreground">Token 估算</span>
                    <span>{contextPack.tokenEstimate || '-'}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted-foreground">来源项</span>
                    <span>{contextPack.items?.length || 0}</span>
                  </div>
                </CardContent>
              </Card>
            )}

            {selectedTask && (
              <Card>
                <CardHeader className="pb-2">
                  <CardTitle className="text-sm">任务详情</CardTitle>
                </CardHeader>
                <CardContent className="space-y-1 text-sm">
                  <p className="font-medium">{selectedTask.title}</p>
                  <p className="text-muted-foreground">{selectedTask.description}</p>
                  <div className="flex justify-between pt-1">
                    <span className="text-muted-foreground">优先级</span>
                    <Badge variant="secondary">{selectedTask.priority}</Badge>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-muted-foreground">状态</span>
                    <Badge variant="outline">{selectedTask.status}</Badge>
                  </div>
                </CardContent>
              </Card>
            )}

            {chapters.length > 0 && (
              <Card>
                <CardHeader className="pb-2">
                  <CardTitle className="text-sm">已有章节</CardTitle>
                </CardHeader>
                <CardContent className="space-y-1 text-sm">
                  {chapters.slice(0, 8).map((ch) => (
                    <div key={ch.id} className="flex justify-between">
                      <span>第 {ch.chapterNo} 章</span>
                      <Badge variant="outline">{ch.status}</Badge>
                    </div>
                  ))}
                </CardContent>
              </Card>
            )}
          </div>
        </div>

        {/* Center workspace */}
        <div className="flex flex-1 flex-col overflow-hidden">
          <Tabs value={activeTab} onValueChange={setActiveTab} className="flex h-full flex-col">
            <div className="border-b px-6 pt-4">
              <TabsList>
                <TabsTrigger value="editor">正文编辑</TabsTrigger>
                <TabsTrigger value="context">上下文包</TabsTrigger>
                <TabsTrigger value="commit">Chapter Commit</TabsTrigger>
                <TabsTrigger value="quality">质量审稿</TabsTrigger>
                <TabsTrigger value="deai">去 AI 化</TabsTrigger>
              </TabsList>
            </div>

            <div className="flex-1 overflow-y-auto p-6">
              <TabsContent value="editor" className="space-y-4">
                <Card>
                  <CardHeader className="pb-2">
                    <CardTitle className="text-base">章节计划</CardTitle>
                  </CardHeader>
                  <CardContent>
                    <Textarea
                      value={plan}
                      onChange={(e) => setPlan(e.target.value)}
                      placeholder="本章目标、场景安排、伏笔埋设计划……"
                      rows={4}
                    />
                  </CardContent>
                </Card>

                <Card className="flex-1">
                  <CardHeader className="pb-2">
                    <div className="flex items-center justify-between">
                      <CardTitle className="text-base">章节正文</CardTitle>
                      <div className="flex gap-2">
                        <Button
                          size="sm"
                          onClick={handleGenerateChapter}
                          disabled={busy.writeChapter || !contextPack}
                        >
                          <Wand2 className="mr-1 h-4 w-4" />
                          生成章节
                        </Button>
                        <Button
                          size="sm"
                          variant="secondary"
                          onClick={handleSaveVersion}
                          disabled={busy.saveVersion || !chapterId}
                        >
                          <Save className="mr-1 h-4 w-4" />
                          保存版本
                        </Button>
                      </div>
                    </div>
                  </CardHeader>
                  <CardContent>
                    <ChapterEditor value={content} onChange={setContent} />
                    <div className="mt-2 flex justify-end text-xs text-muted-foreground">
                      字数约 {content.replace(/<[^>]+>/g, '').length}
                    </div>
                  </CardContent>
                </Card>

                <div className="flex flex-wrap gap-2">
                  <Button
                    variant="outline"
                    onClick={handleQualityReview}
                    disabled={busy.qualityReview || !versionId}
                  >
                    <AlertTriangle className="mr-1 h-4 w-4" />
                    质量检查
                  </Button>
                  <Button
                    variant="outline"
                    onClick={handleDeAiReview}
                    disabled={busy.deaiReview || !versionId}
                  >
                    <Sparkles className="mr-1 h-4 w-4" />
                    去 AI 化检查
                  </Button>
                  <Button
                    variant="outline"
                    onClick={handleExtractCommit}
                    disabled={busy.extractCommit || !versionId}
                  >
                    <GitCommit className="mr-1 h-4 w-4" />
                    抽取 Commit
                  </Button>
                  <Button
                    variant="default"
                    onClick={() => commit && handleApplyCommit(commit.commitJson)}
                    disabled={busy.applyCommit || !commit}
                  >
                    <CheckCircle className="mr-1 h-4 w-4" />
                    应用 Commit
                  </Button>
                </div>
              </TabsContent>

              <TabsContent value="context">
                <ContextPackPreview contextPack={contextPack} />
              </TabsContent>

              <TabsContent value="commit">
                {commit ? (
                  <ChapterCommitReview
                    commit={commit.commitJson}
                    onApply={handleApplyCommit}
                    onReExtract={handleExtractCommit}
                  />
                ) : (
                  <Card>
                    <CardContent className="py-12 text-center text-sm text-muted-foreground">
                      尚未抽取 Chapter Commit，请先在“正文编辑”页点击“抽取 Commit”。
                    </CardContent>
                  </Card>
                )}
              </TabsContent>

              <TabsContent value="quality">
                {qualityReview ? (
                  <div className="space-y-4">
                    <Card>
                      <CardHeader className="pb-2">
                        <CardTitle className="text-base">
                          质量评分：{qualityReview.score ?? '-'}
                        </CardTitle>
                      </CardHeader>
                      <CardContent>
                        <p className="text-sm text-muted-foreground">
                          {qualityReview.summary || '暂无总结'}
                        </p>
                      </CardContent>
                    </Card>
                    <div className="space-y-3">
                      {qualityReview.issues?.map((issue) => (
                        <QualityIssueCard key={issue.id} issue={issue} />
                      ))}
                    </div>
                  </div>
                ) : (
                  <Card>
                    <CardContent className="py-12 text-center text-sm text-muted-foreground">
                      尚未进行质量审稿，请先在“正文编辑”页点击“质量检查”。
                    </CardContent>
                  </Card>
                )}
              </TabsContent>

              <TabsContent value="deai">
                {deaiReview ? (
                  <div className="space-y-4">
                    <Card>
                      <CardHeader className="pb-2">
                        <CardTitle className="text-base">
                          AI 味评分：{deaiReview.aiFlavorScore ?? '-'}
                        </CardTitle>
                      </CardHeader>
                      <CardContent>
                        <p className="text-sm text-muted-foreground">
                          {deaiReview.summary || '暂无总结'}
                        </p>
                        <div className="mt-2 flex flex-wrap gap-2 text-xs">
                          {[
                            { label: '套话', value: deaiReview.clicheScore },
                            { label: '解释感', value: deaiReview.explanationScore },
                            { label: '节奏', value: deaiReview.rhythmScore },
                            { label: '对话', value: deaiReview.dialogueScore },
                            { label: '情绪', value: deaiReview.emotionScore },
                          ].map((s) => (
                            <Badge key={s.label} variant="outline">
                              {s.label}: {s.value ?? '-'}
                            </Badge>
                          ))}
                        </div>
                      </CardContent>
                    </Card>
                    <div className="space-y-3">
                      {deaiReview.issues?.map((issue) => (
                        <AiFlavorIssueCard key={issue.id} issue={issue} />
                      ))}
                    </div>
                  </div>
                ) : (
                  <Card>
                    <CardContent className="py-12 text-center text-sm text-muted-foreground">
                      尚未进行去 AI 化检测，请先在“正文编辑”页点击“去 AI 化检查”。
                    </CardContent>
                  </Card>
                )}
              </TabsContent>
            </div>
          </Tabs>
        </div>

        {/* Right Copilot panel */}
        <div className="flex w-96 flex-col gap-3 border-l bg-card p-4">
          <AiCopilotPanel
            messages={messages}
            onSendMessage={handleCopilotSend}
            loading={streamStatus === 'connecting' || streamStatus === 'streaming'}
            suggestions={[
              '生成上下文包',
              '生成章节',
              '质量检查',
              '去 AI 化检查',
              '抽取 Commit',
            ]}
            className="flex-1"
          />
          <Card className="h-1/3 min-h-[200px]">
            <CardHeader className="pb-2">
              <CardTitle className="text-sm">流式任务状态</CardTitle>
            </CardHeader>
            <CardContent className="h-[calc(100%-60px)] overflow-y-auto">
              {streamError && (
                <div className="mb-2 rounded-md bg-destructive/10 p-2 text-xs text-destructive">
                  {streamError}
                </div>
              )}
              <StreamingTaskSteps steps={steps} />
            </CardContent>
          </Card>
        </div>
      </div>
    </div>
  );
}

export default function WritingStudioPageWrapper() {
  return (
    <Suspense fallback={<div className="p-6">Loading writing studio...</div>}>
      <WritingStudioPage />
    </Suspense>
  );
}
