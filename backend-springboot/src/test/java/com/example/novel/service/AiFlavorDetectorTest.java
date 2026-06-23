package com.example.novel.service;

import com.example.novel.dto.AiFlavorResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiFlavorDetectorTest {

    private AiFlavorDetector detector;

    @BeforeEach
    void setUp() {
        detector = new AiFlavorDetector();
    }

    @Test
    void cleanText_scoresHigh() {
        String text = "林照夜推开破庙的门。风灌进来，带着腐叶的气味。\n\n"
                + "他握紧剑柄，指节发白。墙角蹲着个人影，一动不动。\n\n"
                + "\"你是谁？\"他问。声音比自己预想的稳。\n\n"
                + "那人没答。月光从破顶漏下来，照在一张苍老的脸上。\n\n"
                + "林照夜退了半步。他认出这张脸——三年前死在断剑下的那个人。\n\n"
                + "剑出鞘的声音，比他的心跳更响。";

        AiFlavorResult result = detector.detect(text);

        assertThat(result.getScore()).isGreaterThanOrEqualTo(7.0);
        assertThat(result.getIssues()).isEmpty();
    }

    @Test
    void parallelSentiment_detectedAsMajor() {
        String text = "他不仅感到愤怒，而且感到悲伤，更感到一种深入骨髓的绝望。\n\n"
                + "段落二补充内容用于稀释密度。这里写一些正常的叙述文字。\n\n"
                + "段落三继续叙述，确保有足够长度。普通的描述性文字。\n\n"
                + "段落四。更多普通内容。避免触发其他规则。\n\n"
                + "段落五。继续。普通。叙述。\n\n"
                + "段落六结尾。";

        AiFlavorResult result = detector.detect(text);

        assertThat(result.getIssues()).anyMatch(i -> "parallel_sentiment".equals(i.getType()));
    }

    @Test
    void summaryEnding_detectedAtChapterEnd() {
        String text = "前面的内容很长很长很长很长很长很长很长很长很长很长很长很长很长。\n\n"
                + "更多内容更多内容更多内容更多内容更多内容更多内容更多内容更多内容。\n\n"
                + "继续继续继续继续继续继续继续继续继续继续继续继续继续继续继续。\n\n"
                + "填充填充填充填充填充填充填充填充填充填充填充填充填充填充填充。\n\n"
                + "再填充再填充再填充再填充再填充再填充再填充再填充再填充再填充。\n\n"
                + "故事才刚刚开始。";

        AiFlavorResult result = detector.detect(text);

        assertThat(result.getIssues()).anyMatch(i -> "summary_ending".equals(i.getType()));
    }

    @Test
    void adjectivePileup_loweredScoreWhenDense() {
        // 大量璀璨/磅礴等词
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            sb.append("璀璨磅礴恐怖惊天的力量爆发。");
            if (i % 3 == 0) sb.append("\n\n");
        }

        AiFlavorResult result = detector.detect(sb.toString());

        assertThat(result.getIssues()).anyMatch(i -> "adjective_pileup".equals(i.getType()));
        // 形容词堆砌只扣 0.8 分,score 应低于满分但不强制 <8(取决于是否触发其他规则)
        assertThat(result.getScore()).isLessThan(10.0);
    }

    @Test
    void metaNarration_detectedAsMajor() {
        String text = "正常段落一正常段落一正常段落一正常段落一正常段落一正常段落一。\n\n"
                + "正常段落二正常段落二正常段落二正常段落二正常段落二正常段落二。\n\n"
                + "正常段落三正常段落三正常段落三正常段落三正常段落三正常段落三。\n\n"
                + "正常段落四正常段落四正常段落四正常段落四正常段落四正常段落四。\n\n"
                + "正常段落五正常段落五正常段落五正常段落五正常段落五正常段落五。\n\n"
                + "本章完";

        AiFlavorResult result = detector.detect(text);

        assertThat(result.getIssues()).anyMatch(i -> "meta_narration".equals(i.getType()));
    }

    @Test
    void microExpressionCliche_detectedWhenFrequent() {
        String text = "他眼中闪过一丝疑惑。她嘴角微微上扬。他心中暗道不好。\n\n"
                + "他眼中闪过一丝惊讶。她嘴角微微上扬。他心中暗道原来如此。\n\n"
                + "他眼中闪过一丝愤怒。她嘴角微微上扬。他心中暗道不妙。\n\n"
                + "普通段落四。普通段落四。普通段落四。普通段落四。\n\n"
                + "普通段落五。普通段落五。普通段落五。普通段落五。\n\n"
                + "普通段落六。普通段落六。普通段落六。普通段落六。";

        AiFlavorResult result = detector.detect(text);

        assertThat(result.getIssues()).anyMatch(i -> "micro_expression_cliche".equals(i.getType()));
    }

    @Test
    void emptyText_handledGracefully() {
        AiFlavorResult result = detector.detect("");
        assertThat(result.getScore()).isEqualTo(10.0);
        assertThat(result.getIssues()).isEmpty();
    }

    @Test
    void scoreRangeIsZeroToTen() {
        AiFlavorResult clean = detector.detect("干净的文字。".repeat(20));
        AiFlavorResult dirty = detector.detect("璀璨磅礴恐怖 本章完 故事才刚刚开始".repeat(20));
        assertThat(clean.getScore()).isBetween(0.0, 10.0);
        assertThat(dirty.getScore()).isBetween(0.0, 10.0);
        assertThat(dirty.getScore()).isLessThanOrEqualTo(clean.getScore());
    }
}
