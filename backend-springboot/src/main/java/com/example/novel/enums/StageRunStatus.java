package com.example.novel.enums;

/**
 * 单个阶段执行(stage_run)的状态机。
 *  PENDING  - 已创建待启动
 *  RUNNING  - 执行中
 *  SUCCESS  - 成功完成(作为 checkpoint 的判定依据)
 *  FAILED   - 失败
 *  SKIPPED  - 因 checkpoint 命中而跳过(断点续传时标记)
 */
public enum StageRunStatus {
    PENDING, RUNNING, SUCCESS, FAILED, SKIPPED
}
