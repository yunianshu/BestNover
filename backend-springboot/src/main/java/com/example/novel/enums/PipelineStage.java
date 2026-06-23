package com.example.novel.enums;

/**
 * 流水线阶段枚举。对应 spec §1.1 的 8 阶段 + 3 门禁。
 * 后续阶段(1A/1B/2)会逐步启用更多值。
 */
public enum PipelineStage {
    PLANNER,             // 阶段 1A+:世界观/角色(可选)
    OUTLINE,             // 阶段 1A:大纲生成
    OUTLINE_REVIEW,      // 阶段 1A:大纲评分(门禁1)
    FORESHADOWING_AUDIT, // 阶段 1B:伏笔门禁(门禁2)
    DRAFT,               // 正文生成
    REVIEW,              // 正文评分(门禁3)
    QUALITY_REVIEW,      // 质量审稿
    DEAI_REVIEW,         // 去AI化审稿
    COMMIT_EXTRACT,      // Commit 抽取
    COMMIT_APPLY,        // Commit 应用
    BOOK_REVIEW          // 整本终审
}
