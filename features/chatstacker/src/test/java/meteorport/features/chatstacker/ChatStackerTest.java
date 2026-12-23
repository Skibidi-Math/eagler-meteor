package meteorport.features.chatstacker;

import static org.assertj.core.api.Assertions.assertThat;

import incari.framework.event.ChatEvent;
import org.junit.jupiter.api.Test;

class ChatStackerTest {

    private final ChatStacker module = new ChatStacker();

    /** Runs one line through the module and answers whether it survived. */
    private boolean shown(String message) {
        ChatEvent chat = new ChatEvent();
        chat.reset(message);
        module.onChat(chat);
        return !chat.isCancelled();
    }

    @Test
    void aRepeatInsideTheWindowStacksAway() {
        assertThat(shown("Player joined the game")).isTrue();
        assertThat(shown("Player joined the game")).isFalse();
        assertThat(shown("Player joined the game")).isFalse();
    }

    @Test
    void aRepeatPastTheWindowShowsAgain() {
        assertThat(shown("same line")).isTrue();
        for (int i = 0; i < ChatStacker.RECENCY_LINES; i++) {
            shown("filler " + i);
        }
        assertThat(shown("same line")).isTrue();
    }

    @Test
    void duplicateBlankLinesCollapse() {
        assertThat(shown("")).isTrue();
        assertThat(shown("")).isFalse();
        assertThat(shown("x")).isTrue();
        assertThat(shown("")).isTrue();
    }

    @Test
    void separatorsPassThroughEvenRepeated() {
        assertThat(shown("-----")).isTrue();
        assertThat(shown("-----")).isTrue();
        assertThat(shown("=====")).isTrue();
    }

    @Test
    void surroundingSpacesDontHideARepeat() {
        // The mod compares the Component: same characters, so the strip decides, not the case.
        assertThat(shown("Welcome! ")).isTrue();
        assertThat(shown("Welcome!")).isFalse();
        assertThat(shown("Welcome!")).isFalse();
    }
}
