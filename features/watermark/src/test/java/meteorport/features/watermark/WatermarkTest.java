package meteorport.features.watermark;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class WatermarkTest {

    @Test
    void theModsDefaultTextParsesIntoItsTwoColors() {
        List<Watermark.Run> runs = Watermark.runs("\u00a7bDupersUnited \u00a77(discord.gg/dupes)");
        assertThat(runs).hasSize(2);
        // The space before the second code draws in the first color, as the mod's draw does.
        assertThat(runs.get(0).text()).isEqualTo("DupersUnited ");
        assertThat(runs.get(0).color()).isEqualTo(0xFF55FFFF);
        assertThat(runs.get(1).text()).isEqualTo("(discord.gg/dupes)");
        assertThat(runs.get(1).color()).isEqualTo(0xFFAAAAAA);
    }

    @Test
    void anUnknownCodeRendersWhite() {
        List<Watermark.Run> runs = Watermark.runs("\u00a7zweird");
        assertThat(runs).hasSize(1);
        assertThat(runs.get(0).color()).isEqualTo(0xFFFFFFFF);
        assertThat(runs.get(0).text()).isEqualTo("weird");
    }

    @Test
    void aLineWithoutCodesIsOneWhiteRun() {
        List<Watermark.Run> runs = Watermark.runs("plain text");
        assertThat(runs).hasSize(1);
        assertThat(runs.get(0).text()).isEqualTo("plain text");
        assertThat(runs.get(0).color()).isEqualTo(0xFFFFFFFF);
    }

    @Test
    void codesDoNotEndUpInTheDrawnText() {
        List<Watermark.Run> runs = Watermark.runs("a\u00a7lb");
        assertThat(runs).hasSize(2);
        assertThat(runs.get(0).text()).isEqualTo("a");
        assertThat(runs.get(1).text()).isEqualTo("b");
    }
}
