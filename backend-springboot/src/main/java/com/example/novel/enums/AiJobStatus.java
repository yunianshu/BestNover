package com.example.novel.enums;

/**
 * 单次 LLM 调用(ai_job)的状态机。
 *  PENDING  - 已创建待调用
 *  RUNNING  - 调用中
 *  SUCCESS  - 成功(output_text 保留原始输出供排查)
 *  FAILED   - 失败(error_message 记录原因)
 */
public enum AiJobStatus {
    PENDING, RUNNING, SUCCESS, FAILED
}
