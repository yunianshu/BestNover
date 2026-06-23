package com.example.novel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 流水线门槛配置(spec §7.5)。
 * 阶段 1A/1B 用 8.0(调试期现实),阶段 2 升到 8.5。
 * 不同题材/模型差异大,配置化避免硬编码。
 *
 * application.yml 示例:
 *   novel:
 *     gate:
 *       outline-pass-score: 8.0
 *       draft-pass-score: 8.0
 *       book-final-score: 7.5
 *       ai-flavor-min-score: 7.0
 *       max-outline-rounds: 3
 *       outline-race-candidates: 3
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "novel.gate")
public class NovelGateProperties {
    /** 大纲审查通过门槛 */
    private double outlinePassScore = 8.0;
    /** 正文审查通过门槛 */
    private double draftPassScore = 8.0;
    /** 整本终审门槛(阶段1观察指标,阶段2硬门禁) */
    private double bookFinalScore = 7.5;
    /** AI 味最低分(低于此不得通过) */
    private double aiFlavorMinScore = 7.0;
    /** 大纲赛马最大轮次 */
    private int maxOutlineRounds = 3;
    /** 每轮大纲候选数 */
    private int outlineRaceCandidates = 3;
    /** 每轮正文候选数(Phase 2) */
    private int draftRaceCandidates = 3;
}
