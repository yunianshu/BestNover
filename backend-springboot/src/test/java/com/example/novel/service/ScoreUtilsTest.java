package com.example.novel.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ScoreUtilsTest {

    @Test
    void percentScoreIsClampedToZeroAndHundred() {
        assertThat(ScoreUtils.clampPercentScore(120, 70)).isEqualTo(100);
        assertThat(ScoreUtils.clampPercentScore(-5, 70)).isEqualTo(0);
    }

    @Test
    void percentScoreSupportsDecimalAndSlashFormats() {
        assertThat(ScoreUtils.clampPercentScore("88.6", 70)).isEqualTo(89);
        assertThat(ScoreUtils.clampPercentScore("8.5/10", 70)).isEqualTo(85);
        assertThat(ScoreUtils.clampPercentScore("120/100", 70)).isEqualTo(100);
    }

    @Test
    void invalidPercentScoreFallsBackAndClampsDefault() {
        assertThat(ScoreUtils.clampPercentScore("优秀", 70)).isEqualTo(70);
        assertThat(ScoreUtils.clampPercentScore("NaN", 70)).isEqualTo(70);
        assertThat(ScoreUtils.clampPercentScore(null, 120)).isEqualTo(100);
    }

    @Test
    void outlineScoreIsClampedToZeroAndTen() {
        assertThat(ScoreUtils.normalizeOutlineScore(12)).isEqualTo(10.0);
        assertThat(ScoreUtils.normalizeOutlineScore(-1)).isEqualTo(0.0);
        assertThat(ScoreUtils.clampOutlineScore(11.5f)).isEqualTo(10.0f);
    }

    @Test
    void outlineScoreSupportsHundredPointNotation() {
        assertThat(ScoreUtils.normalizeOutlineScore("85/100")).isEqualTo(8.5);
        assertThat(ScoreUtils.normalizeOutlineScore("8.5/10")).isEqualTo(8.5);
        assertThat(ScoreUtils.normalizeOutlineScore("85%")).isEqualTo(8.5);
    }
}
