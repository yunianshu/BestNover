package com.example.novel;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 0 测试基线冒烟测试。
 *
 * 说明:本测试不使用 @SpringBootTest 全 context 加载,因为项目存在 pgvector 特有的
 * Embedding 实体(VECTOR(1536) + JSONB columnDefinition),在 H2 上会 DDL 失败。
 * Phase 0 的 Service 测试(Task 6/7/8)统一用纯 Mockito(@ExtendWith(MockitoExtension.class)),
 * 不依赖真实数据库/Redis,因此无需 H2 依赖或测试 application.yml。
 *
 * 本冒烟测试仅验证主类可实例化,作为 maven-surefire 能运行的基线。
 */
class NovelMemoryEngineApplicationTests {

    @Test
    void mainClassCanBeInstantiated() {
        NovelMemoryEngineApplication app = new NovelMemoryEngineApplication();
        assertThat(app).isNotNull();
    }
}
