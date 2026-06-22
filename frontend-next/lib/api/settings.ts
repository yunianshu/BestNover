export interface LocalAiPreset {
  name: string;
  baseUrl: string;
  available: boolean;
  models: { id: string; name: string }[];
  defaultModel: string;
}

export interface ExternalAiConfig {
  provider: 'openai' | 'anthropic';
  apiKey?: string;
  apiKeySet: boolean;
  apiKeyMasked?: string;
  baseUrl: string;
  model: string;
  source: string;
}

export interface AiConfig {
  provider: string;
  baseUrl: string;
  model: string;
  embeddingModel?: string;
  apiKeySet: boolean;
}

export interface AiConfigRequest {
  provider?: string;
  apiKey?: string;
  baseUrl?: string;
  model?: string;
  embeddingModel?: string;
}

function mapConfig(data: any): AiConfig {
  return {
    provider: data.provider || data.protocol || 'openai',
    baseUrl: data.base_url || data.baseUrl || '',
    model: data.model || '',
    embeddingModel: data.embedding_model || data.embeddingModel || '',
    apiKeySet: data.api_key_set ?? data.apiKeySet ?? false,
  };
}

export async function getAiConfig(): Promise<AiConfig> {
  const res = await fetch('/api/settings/ai');
  if (!res.ok) {
    throw new Error('获取 AI 配置失败');
  }
  const data = await res.json();
  return mapConfig(data);
}

export async function updateAiConfig(data: AiConfigRequest): Promise<AiConfig> {
  const res = await fetch('/api/settings/ai', {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data),
  });
  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || '保存 AI 配置失败');
  }
  const resp = await res.json();
  return mapConfig(resp);
}

export async function discoverLocalModels(): Promise<Record<string, LocalAiPreset>> {
  const res = await fetch('/api/settings/ai/local-models');
  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || '发现本地 AI 失败');
  }
  return res.json();
}

export async function discoverExternalConfigs(): Promise<Record<string, ExternalAiConfig>> {
  const res = await fetch('/api/settings/ai/external-configs');
  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || '读取外部 AI 配置失败');
  }
  return res.json();
}

export async function applyExternalConfig(source: string): Promise<AiConfig> {
  const res = await fetch('/api/settings/ai/apply-external', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ source }),
  });
  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.message || '应用外部配置失败');
  }
  const resp = await res.json();
  return mapConfig(resp);
}


