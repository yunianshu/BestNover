# AI 长篇小说创作系统 MVP 实施说明

> 实施版本：v0.2（AI 前端版）
> 实施日期：2026-06-22

## 1. 已实现范围

按照 `plan/AI长篇小说创作系统_MVP落地实施文档_v0.2_AI前端版.md` 的指引，已完成 MVP 核心闭环：

```text
项目 → 小说圣经 → 角色 / 伏笔 → 写作任务 → 上下文包 → AI 写章
  → 质量检查 → 去 AI 化 → Chapter Commit → 应用状态 → 下一章任务
```

### 1.1 后端（backend-springboot）

- 核心 CRUD：项目、小说圣经、章节、章节版本、角色、角色状态、伏笔、剧情线、任务
- AI 模块：上下文包装配、AI 写章、Chapter Commit 抽取/应用、质量审稿、去 AI 化审稿、检索
- Worker 集成：Redis 任务队列、SSE 流式状态、内部回调接口
- 数据库：PostgreSQL + pgvector，schema.sql 自动初始化

### 1.2 AI Worker（ai-worker-python）

- FastAPI 服务 + Redis 任务消费
- 任务类型：上下文包装配、章节生成、Chapter Commit 抽取、质量审稿、去 AI 化、Embedding、摘要
- OpenAI 兼容 LLM 封装，支持 JSON 模式与重试
- 调用后端 API 回写结果

### 1.3 前端（frontend-next）

- Next.js 14 + TypeScript + Tailwind CSS + shadcn/ui 风格
- AI Command Center 首页
- 项目 / 小说圣经 / 章节 / 角色 / 伏笔 / 任务 管理页面
- AI Writing Studio（三栏：任务/上下文包、编辑器/Commit/审稿、AI Copilot 面板）
- 流式任务步骤、上下文包预览、Chapter Commit 可视化审核、质量问题/去 AI 化卡片

## 2. 项目结构

```text
.
├── backend-springboot/          Spring Boot 后端
│   ├── src/main/java/com/example/novel/
│   │   ├── controller/          REST API
│   │   ├── service/             业务逻辑
│   │   ├── domain/              JPA 实体
│   │   ├── repository/          数据访问
│   │   ├── dto/                 请求/响应对象
│   │   ├── enums/               状态枚举
│   │   └── config/              配置类
│   ├── src/main/resources/schema.sql
│   ├── Dockerfile
│   └── pom.xml
├── ai-worker-python/            Python AI Worker
│   ├── app/
│   │   ├── main.py              FastAPI 入口
│   │   ├── jobs/worker.py       任务消费
│   │   ├── llm/client.py        LLM 调用
│   │   ├── backend/client.py    后端 API 客户端
│   │   ├── prompts/             Prompt 模板
│   │   ├── extractors/          JSON 抽取
│   │   ├── reviewers/           审稿解析
│   │   └── embeddings/          Embedding 生成
│   ├── Dockerfile
│   └── requirements.txt
├── frontend-next/               Next.js 前端
│   ├── app/                     页面
│   ├── components/              组件
│   ├── lib/api/                 API 封装
│   ├── lib/ai/                  AI 流式
│   ├── Dockerfile
│   └── package.json
├── docker-compose.yml
└── README.md
```

## 3. 环境要求

- JDK 17+
- Maven 3.9+
- Node.js 20+
- Python 3.11+
- PostgreSQL 16 + pgvector
- Redis 7

## 4. 本地开发启动

### 4.1 启动基础设施

```bash
# 如果已安装 PostgreSQL + pgvector 和 Redis，直接启动即可。
# 也可以使用 Docker（需本地安装 Docker）：
docker-compose up -d postgres redis
```

### 4.2 启动后端

```bash
cd backend-springboot
mvn spring-boot:run
```

后端默认端口：`http://localhost:8080`

可配置环境变量：

```bash
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/novel_memory
SPRING_DATASOURCE_USERNAME=novel
SPRING_DATASOURCE_PASSWORD=novel123
REDIS_HOST=localhost
REDIS_PORT=6379
AI_WORKER_BASE_URL=http://localhost:8000
AI_WORKER_SYNC_FALLBACK=true   # true 时无需真实 Worker 即可生成占位正文
```

### 4.3 启动 AI Worker（可选，MVP 有同步回退）

```bash
cd ai-worker-python
python -m venv .venv
source .venv/Scripts/activate  # Windows Git Bash
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

Worker 环境变量：

```bash
BACKEND_BASE_URL=http://localhost:8080
REDIS_HOST=localhost
REDIS_PORT=6379
LLM_API_KEY=your-llm-api-key
LLM_BASE_URL=https://api.openai.com/v1   # 或其他 OpenAI 兼容接口
LLM_MODEL=gpt-4o-mini
```

### 4.4 启动前端

```bash
cd frontend-next
npm install
npm run dev
```

前端默认端口：`http://localhost:3000`

前端通过 Next.js rewrite 代理 `/api/*` 到 `http://localhost:8080/api/*`。

## 5. Docker Compose 全栈启动

```bash
# 配置 LLM（如使用真实 Worker）
export LLM_API_KEY=your-llm-api-key
export LLM_BASE_URL=https://api.openai.com/v1

# 启动全部服务
docker-compose up -d

# 查看日志
docker-compose logs -f backend
docker-compose logs -f ai-worker
docker-compose logs -f frontend-next
```

访问：

- 前端：`http://localhost:3000`
- 后端 API：`http://localhost:8080`

## 6. 核心 API 速查

### 6.1 项目 / 小说圣经 / 章节 / 角色 / 伏笔 / 任务

```http
POST   /api/projects
GET    /api/projects
GET    /api/projects/{id}
PUT    /api/projects/{id}

GET    /api/projects/{projectId}/bible
POST   /api/projects/{projectId}/bible
PUT    /api/bible/{id}

GET    /api/projects/{projectId}/chapters
POST   /api/projects/{projectId}/chapters
GET    /api/chapters/{id}
PUT    /api/chapters/{id}
POST   /api/chapters/{id}/versions
GET    /api/chapters/{id}/versions

GET    /api/projects/{projectId}/characters
POST   /api/projects/{projectId}/characters
GET    /api/characters/{id}
PUT    /api/characters/{id}
POST   /api/characters/{id}/states

GET    /api/projects/{projectId}/foreshadowings
POST   /api/projects/{projectId}/foreshadowings
PUT    /api/foreshadowings/{id}

GET    /api/projects/{projectId}/tasks
POST   /api/projects/{projectId}/tasks
PUT    /api/tasks/{id}
POST   /api/tasks/{id}/complete
```

### 6.2 AI 创作

```http
POST   /api/projects/{projectId}/context-packs
GET    /api/context-packs/{id}
POST   /api/context-packs/{id}/preview

POST   /api/projects/{projectId}/ai/write-chapter
POST   /api/projects/{projectId}/ai/extract-commit
POST   /api/projects/{projectId}/ai/apply-commit
GET    /api/chapter-commits/{id}

POST   /api/chapters/{chapterId}/quality/review
GET    /api/chapters/{chapterId}/quality/reviews

POST   /api/chapters/{chapterId}/deai/review
GET    /api/chapters/{chapterId}/deai/reviews

GET    /api/ai/jobs/{jobId}/stream
```

## 7. MVP 使用流程

1. 打开前端 `http://localhost:3000`
2. 创建小说项目
3. 进入项目 → 小说圣经，添加世界观、规则、文风等设定
4. 进入角色管理，添加角色及角色状态
5. 进入伏笔管理，添加伏笔
6. 进入任务中心，创建“写第 X 章”任务
7. 进入 AI Writing Studio
   - 选择任务
   - 点击“生成上下文包”
   - 预览上下文包
   - 点击“生成章节正文”
   - 查看占位正文（无 Worker）或真实 LLM 生成内容（有 Worker）
   - 保存版本
   - 触发质量检查 / 去 AI 化检查
   - 抽取 Chapter Commit
   - 可视化审核后点击“应用”
8. 系统自动更新角色状态、伏笔状态、任务、摘要
9. 创建下一章任务，重复流程

## 8. 已知限制与后续方向

### MVP 已知限制

- 无真实 embedding 模型，语义检索为占位实现
- 质量 / 去 AI 化在同步回退模式下不调用 LLM
- 多模型调度、多用户权限、OpenSearch、读者期待、人物关系图谱 未实现
- 前端为 AI 工作台初版，视觉可继续打磨

### 后续阶段

- 第二阶段：章节设计卡、场景卡、多维质量审稿、修改任务、人物关系日志
- 第三阶段：OpenSearch、MinIO、批量摘要重建、混合检索、上下文预算控制
- 第四阶段：多模型调度、权限协作、导出发布、审计日志

## 9. 常见问题

**Q：不配置 LLM 能用吗？**
A：可以。后端默认开启 `AI_WORKER_SYNC_FALLBACK=true`，会生成占位正文，前端所有流程可跑通。

**Q：配置 LLM 后 Worker 不消费任务？**
A：检查 Redis 队列名称是否一致。当前约定：队列 `novel:jobs:queue`，任务状态键 `novel:jobs:{jobId}`。

**Q：pgvector 报错？**
A：确保 PostgreSQL 镜像使用 `pgvector/pgvector:pg16`，且 `schema.sql` 中执行了 `CREATE EXTENSION IF NOT EXISTS vector;`。

**Q：前端无法连接后端？**
A：检查 `next.config.js` 中的 rewrite 目标，以及 `NEXT_PUBLIC_API_BASE_URL` 环境变量。
