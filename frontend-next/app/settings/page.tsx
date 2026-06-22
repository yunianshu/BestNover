'use client';

import { useEffect, useState } from 'react';
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Badge } from '@/components/ui/badge';
import {
  getAiConfig,
  updateAiConfig,
  discoverLocalModels,
  discoverExternalConfigs,
  applyExternalConfig,
  type AiConfig,
  type AiConfigRequest,
  type LocalAiPreset,
  type ExternalAiConfig,
} from '@/lib/api/settings';

export default function SettingsPage() {
  const [config, setConfig] = useState<AiConfig | null>(null);
  const [form, setForm] = useState<AiConfigRequest>({});
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [localModels, setLocalModels] = useState<Record<string, LocalAiPreset> | null>(null);
  const [externalConfigs, setExternalConfigs] = useState<Record<string, ExternalAiConfig> | null>(null);
  const [discovering, setDiscovering] = useState(false);

  async function load() {
    try {
      setLoading(true);
      setError('');
      const data = await getAiConfig();
      setConfig(data);
      setForm({
        provider: data.provider,
        baseUrl: data.baseUrl,
        model: data.model,
        embeddingModel: data.embeddingModel || '',
      });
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
      setSaving(true);
      setError('');
      setMessage('');
      const data = await updateAiConfig(form);
      setConfig(data);
      setMessage('AI 配置已保存并生效');
      setForm((prev) => ({ ...prev, apiKey: '' }));
    } catch (e: any) {
      setError(e.message || '保存失败');
    } finally {
      setSaving(false);
    }
  }

  async function handleDiscover() {
    try {
      setDiscovering(true);
      setError('');
      const [models, externals] = await Promise.all([
        discoverLocalModels(),
        discoverExternalConfigs(),
      ]);
      setLocalModels(models);
      setExternalConfigs(externals);
    } catch (e: any) {
      setError(e.message || '发现外部配置失败');
    } finally {
      setDiscovering(false);
    }
  }

  async function handleApplyExternal(source: string) {
    try {
      setSaving(true);
      setError('');
      setMessage('');
      const data = await applyExternalConfig(source);
      setConfig(data);
      setForm({
        provider: data.provider,
        baseUrl: data.baseUrl,
        model: data.model,
        embeddingModel: data.embeddingModel || '',
      });
      setMessage(`已应用 ${source === 'claude' ? 'Claude' : 'Codex'} 配置`);
    } catch (e: any) {
      setError(e.message || '应用失败');
    } finally {
      setSaving(false);
    }
  }

  function applyPreset(preset: LocalAiPreset) {
    setForm((prev) => ({
      ...prev,
      provider: 'openai',
      baseUrl: preset.baseUrl,
      model: preset.defaultModel,
      apiKey: 'local',
    }));
    setMessage(`已选择 ${preset.name}：${preset.defaultModel || '请手动填写模型名'}`);
  }

  return (
    <div className="space-y-6 max-w-3xl">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">系统设置</h1>
        <p className="text-muted-foreground">管理 AI Worker 与系统环境配置</p>
      </div>

      {error && (
        <div className="rounded-md border border-destructive/50 bg-destructive/10 p-4 text-sm text-destructive">
          {error}
        </div>
      )}
      {message && (
        <div className="rounded-md border border-green-500/50 bg-green-500/10 p-4 text-sm text-green-700">
          {message}
        </div>
      )}

      <Card>
        <CardHeader>
          <CardTitle>环境信息</CardTitle>
          <CardDescription>前端 API 代理配置</CardDescription>
        </CardHeader>
        <CardContent className="space-y-2 text-sm">
          <p>
            API 基地址：<code className="rounded bg-muted px-1">{process.env.NEXT_PUBLIC_API_BASE_URL || 'http://localhost:8080'}</code>
          </p>
          <p className="text-muted-foreground">
            如需修改后端地址，请在启动时设置环境变量 NEXT_PUBLIC_API_BASE_URL。
          </p>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>外部 AI 配置</CardTitle>
          <CardDescription>自动读取 Cursor / Claude 的 settings.json 和环境变量</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <p className="text-sm text-muted-foreground">
            点击「扫描外部配置」查找本机已配置的 Claude、Codex / OpenAI 凭据。
          </p>
          <Button variant="outline" onClick={handleDiscover} disabled={discovering || loading}>
            {discovering ? '扫描中…' : '扫描外部配置'}
          </Button>

          {externalConfigs && Object.keys(externalConfigs).length === 0 && (
            <p className="text-sm text-muted-foreground">未找到外部配置。</p>
          )}

          {externalConfigs && Object.entries(externalConfigs).map(([key, cfg]) => (
            <div key={key} className="rounded-md border p-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <span className="font-medium">{key === 'claude' ? 'Claude' : 'OpenAI / Codex'}</span>
                  <Badge variant={cfg.apiKeySet ? 'default' : 'secondary'}>
                    {cfg.apiKeySet ? '已配置' : '未配置'}
                  </Badge>
                </div>
                <Button size="sm" variant="outline" disabled={!cfg.apiKeySet || saving} onClick={() => handleApplyExternal(key)}>
                  使用此配置
                </Button>
              </div>
              <p className="mt-1 text-xs text-muted-foreground">来源：{cfg.source}</p>
              <p className="text-xs text-muted-foreground">Base URL：{cfg.baseUrl}</p>
              <p className="text-xs text-muted-foreground">模型：{cfg.model}</p>
              {cfg.apiKeyMasked && (
                <p className="text-xs text-muted-foreground">Key：{cfg.apiKeyMasked}</p>
              )}
            </div>
          ))}

          {localModels && Object.keys(localModels).length > 0 && (
            <div className="space-y-3 pt-2 border-t">
              <p className="text-sm font-medium">本地 AI 服务</p>
              {Object.entries(localModels).map(([key, preset]) => (
                <div key={key} className="rounded-md border p-3">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <span className="font-medium">{preset.name}</span>
                      <Badge variant={preset.available ? 'default' : 'secondary'}>
                        {preset.available ? '可用' : '未检测到'}
                      </Badge>
                    </div>
                    <Button
                      size="sm"
                      variant="outline"
                      disabled={!preset.available}
                      onClick={() => applyPreset(preset)}
                    >
                      使用此服务
                    </Button>
                  </div>
                  <p className="mt-1 text-xs text-muted-foreground">{preset.baseUrl}</p>
                  {preset.models.length > 0 && (
                    <div className="mt-2 flex flex-wrap gap-1">
                      {preset.models.slice(0, 5).map((m) => (
                        <Badge key={m.id} variant="outline" className="text-xs">
                          {m.name}
                        </Badge>
                      ))}
                      {preset.models.length > 5 && (
                        <Badge variant="outline" className="text-xs">+{preset.models.length - 5}</Badge>
                      )}
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>AI 模型配置</CardTitle>
          <CardDescription>配置 AI Worker 的 LLM 供应商与模型</CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="flex items-center gap-2">
              <Label>API Key 状态</Label>
              {config ? (
                <Badge variant={config.apiKeySet ? 'default' : 'destructive'}>
                  {config.apiKeySet ? '已配置' : '未配置'}
                </Badge>
              ) : (
                <Badge variant="outline">加载中</Badge>
              )}
            </div>

            <div className="space-y-2">
              <Label htmlFor="provider">Provider</Label>
              <Input
                id="provider"
                placeholder="openai 或 anthropic"
                value={form.provider || ''}
                onChange={(e) => setForm({ ...form, provider: e.target.value })}
              />
              <p className="text-xs text-muted-foreground">
                支持 openai（OpenAI/Codex/本地兼容）和 anthropic（Claude）。
              </p>
            </div>

            <div className="space-y-2">
              <Label htmlFor="apiKey">API Key</Label>
              <Input
                id="apiKey"
                type="password"
                placeholder={config?.apiKeySet ? '已配置，输入新值可覆盖' : '请输入 API Key'}
                value={form.apiKey || ''}
                onChange={(e) => setForm({ ...form, apiKey: e.target.value })}
              />
              <p className="text-xs text-muted-foreground">
                Claude 使用 ANTHROPIC_API_KEY 或 ANTHROPIC_AUTH_TOKEN；Codex 使用 OPENAI_API_KEY；本地模型可任意填写。
              </p>
            </div>

            <div className="space-y-2">
              <Label htmlFor="baseUrl">Base URL</Label>
              <Input
                id="baseUrl"
                placeholder="https://api.openai.com/v1"
                value={form.baseUrl || ''}
                onChange={(e) => setForm({ ...form, baseUrl: e.target.value })}
              />
              <p className="text-xs text-muted-foreground">
                Claude 示例：https://api.anthropic.com；本地 Ollama：http://localhost:11434/v1
              </p>
            </div>

            <div className="space-y-2">
              <Label htmlFor="model">模型</Label>
              <Input
                id="model"
                placeholder="gpt-4o-mini 或 claude-3-5-sonnet-20241022"
                value={form.model || ''}
                onChange={(e) => setForm({ ...form, model: e.target.value })}
              />
            </div>

            <div className="space-y-2">
              <Label htmlFor="embeddingModel">Embedding 模型</Label>
              <Input
                id="embeddingModel"
                placeholder="text-embedding-3-small"
                value={form.embeddingModel || ''}
                onChange={(e) => setForm({ ...form, embeddingModel: e.target.value })}
              />
              <p className="text-xs text-muted-foreground">
                留空则与上方模型保持一致。
              </p>
            </div>

            <Button type="submit" disabled={saving || loading}>
              {saving ? '保存中…' : '保存配置'}
            </Button>
          </form>
        </CardContent>
      </Card>
    </div>
  );
}
