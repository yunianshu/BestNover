package com.example.novel.enums;

/**
 * 大纲状态机。
 *  DRAFT    - 刚生成待审
 *  REVIEWED - 已审查(可能通过或不通过,看 overall_score)
 *  FINAL    - 审查通过,可被 Writer 引用
 *  REJECTED - 多轮重生成仍未通过门禁
 */
public enum OutlineStatus {
    DRAFT, REVIEWED, FINAL, REJECTED
}
