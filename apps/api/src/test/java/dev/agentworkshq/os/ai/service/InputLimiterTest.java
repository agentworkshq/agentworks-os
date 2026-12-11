package dev.agentworkshq.os.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.agentworkshq.os.ai.dto.AiDataBlock;
import java.util.List;
import org.junit.jupiter.api.Test;

class InputLimiterTest {

    @Test
    void textWithinTheLimitIsKeptAsItIs() {
        var result = InputLimiter.limit(List.of(new AiDataBlock("notes", "short text")), 100);

        assertThat(result.truncated()).isFalse();
        assertThat(result.blocks()).extracting(AiDataBlock::text).containsExactly("short text");
    }

    @Test
    void longTextIsCutAtTheLastWordThatFits() {
        var result = InputLimiter.limit(List.of(new AiDataBlock("notes", "alpha beta gamma delta")), 14);

        assertThat(result.truncated()).isTrue();
        assertThat(result.blocks().get(0).text()).isEqualTo("alpha beta");
    }

    @Test
    void aWordThatEndsExactlyAtTheLimitIsKept() {
        assertThat(InputLimiter.cut("alpha beta gamma", 10)).isEqualTo("alpha beta");
    }

    @Test
    void textWithoutSpacesIsCutAtTheLimit() {
        assertThat(InputLimiter.cut("abcdefghij", 4)).isEqualTo("abcd");
    }

    @Test
    void aCharacterOutsideTheBasicPlaneIsNeverSplit() {
        String text = "ab" + "😀".repeat(5);

        String cut = InputLimiter.cut(text, 3);

        assertThat(cut).isEqualTo("ab");
        assertThat(Character.isHighSurrogate(cut.charAt(cut.length() - 1))).isFalse();
    }

    @Test
    void theLimitCountsAllBlocksTogetherAndBlocksAfterTheCutAreLeftOut() {
        var result = InputLimiter.limit(List.of(
                new AiDataBlock("one", "aaaa bbbb"),
                new AiDataBlock("two", "cccc dddd eeee"),
                new AiDataBlock("three", "ffff")), 16);

        assertThat(result.truncated()).isTrue();
        assertThat(result.blocks()).extracting(AiDataBlock::label).containsExactly("one", "two");
        assertThat(result.blocks().get(1).text()).isEqualTo("cccc");
    }

    @Test
    void aBlockWithNoRoomLeftIsLeftOutAndReported() {
        var result = InputLimiter.limit(List.of(new AiDataBlock("one", "aaaa"), new AiDataBlock("two", "bbbb")), 4);

        assertThat(result.truncated()).isTrue();
        assertThat(result.blocks()).extracting(AiDataBlock::label).containsExactly("one");
    }
}
