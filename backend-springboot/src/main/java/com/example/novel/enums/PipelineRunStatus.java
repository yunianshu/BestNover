package com.example.novel.enums;

/**
 * 流水线运行实例(pipeline_run)的状态机。
 *  PENDING  - 已创建待启动(当前未使用,startRun 直接进 RUNNING)
 *  RUNNING  - 运行中
 *  SUCCESS  - 所有章节完成
 *  FAILED   - 某章失败导致终止(错误可恢复,但有持久记录)
 *  STOPPED  - 用户主动停止(区别于 FAILED:非异常退出)
 */
public enum PipelineRunStatus {
    PENDING, RUNNING, SUCCESS, FAILED, STOPPED
}
