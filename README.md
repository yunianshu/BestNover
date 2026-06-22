# AI 长篇小说创作系统（Novel Memory Engine）

基于长期记忆、上下文装配、Chapter Commit 和审稿闭环的 AI 长篇小说创作中台。

## 技术栈

- **前端**：Next.js + React + TypeScript + Tailwind CSS + shadcn/ui + Vercel AI SDK
- **后端**：Spring Boot + PostgreSQL + pgvector + Redis
- **AI Worker**：Python + LLM Provider
- **部署**：Docker Compose

## MVP 核心闭环

```text
创建项目 → 小说圣经 → 角色 / 伏笔 → 写作任务 → 上下文包 → AI 写章
  → 质量检查 → 去 AI 化 → Chapter Commit → 应用状态 → 下一章任务
```

## 快速启动

```bash
docker-compose up -d
```

- 前端：http://localhost:3000
- 后端 API：http://localhost:8080

## 项目结构

```text
backend-springboot/   Spring Boot 后端
ai-worker-python/     Python AI Worker
frontend-next/        Next.js 前端
docker-compose.yml    本地编排
```
