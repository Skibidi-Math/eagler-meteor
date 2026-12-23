package meteorport.features.namechanger;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class NameChangerTest {

    @Test
    void theNicknameReplacesTheSessionName() {
        assertThat(NameChanger.apply("Steve has joined", "Steve", "Duper", false, true))
                .isEqualTo("Duper has joined");
    }

    @Test
    void everyMentionChanges() {
        assertThat(NameChanger.apply("Steve to Steve: hi Steve", "Steve", "Duper", false, true))
                .isEqualTo("Duper to Duper: hi Duper");
    }

    @Test
    void censorKeepsTwoLettersAndStarsTheRest() {
        assertThat(NameChanger.apply("Steve was slain", "Steve", "Duper", true, true))
                .isEqualTo("St*** was slain");
    }

    @Test
    void aShortNameIsLeftUncensored() {
        assertThat(NameChanger.apply("Bo was slain", "Bo", "Duper", true, true))
                .isEqualTo("Bo was slain");
    }

    @Test
    void ampersandMeansTheCodeMark() {
        assertThat(NameChanger.apply("Steve joined", "Steve", "&aDuper", false, true))
                .isEqualTo("\u00a7aDuper joined");
    }

    @Test
    void theModuleOffLeavesTheLineAlone() {
        assertThat(NameChanger.apply("Steve joined", "Steve", "Duper", false, false))
                .isEqualTo("Steve joined");
    }

    @Test
    void nullBecomesEmpty() {
        assertThat(NameChanger.apply(null, "Steve", "Duper", false, true)).isEmpty();
    }
}
