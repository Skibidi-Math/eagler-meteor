package meteorport.features.payall;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PayAllTest {

    @Test
    void amountsReadWithTheirSuffixes() {
        assertThat(PayAll.shortNumber("1000")).isEqualTo(1000L);
        assertThat(PayAll.shortNumber("5k")).isEqualTo(5_000L);
        assertThat(PayAll.shortNumber("2.5m")).isEqualTo(2_500_000L);
        assertThat(PayAll.shortNumber("1b")).isEqualTo(1_000_000_000L);
        assertThat(PayAll.shortNumber("2t")).isEqualTo(2_000_000_000_000L);
        assertThat(PayAll.shortNumber("")).isNull();
        assertThat(PayAll.shortNumber("abc")).isNull();
        assertThat(PayAll.shortNumber("-5")).isEqualTo(-5L);
    }

    @Test
    void theAmountRulesArePayEveryones() {
        assertThat(PayAll.parseAmount("1000").error()).isNull();
        assertThat(PayAll.parseAmount("1000").min()).isEqualTo(1000);
        assertThat(PayAll.parseAmount("500-1000").error()).isNull();
        assertThat(PayAll.parseAmount("500-1000").min()).isEqualTo(500);
        assertThat(PayAll.parseAmount("500-1000").max()).isEqualTo(1000);
        assertThat(PayAll.parseAmount("100-200-300").error()).isEqualTo("Invalid range! Use: min-max");
        assertThat(PayAll.parseAmount("abc-200").error()).isEqualTo("Invalid range format!");
        assertThat(PayAll.parseAmount("500-100").error()).isEqualTo("Invalid range! max >= min >= 1");
        assertThat(PayAll.parseAmount("0-100").error()).isEqualTo("Invalid range! max >= min >= 1");
        assertThat(PayAll.parseAmount("0").error()).isEqualTo("Amount must be >= 1");
        assertThat(PayAll.parseAmount("abc").error()).isEqualTo("Invalid amount!");
    }

    @Test
    void selectorWordsAndBadLengthsNeverPass() {
        assertThat(PayAll.isValidPlayerName("Steve")).isTrue();
        assertThat(PayAll.isValidPlayerName("Steve_123")).isTrue();
        assertThat(PayAll.isValidPlayerName(".geysername")).isTrue();
        assertThat(PayAll.isValidPlayerName("ab")).isFalse();
        assertThat(PayAll.isValidPlayerName("thisnameistoolong")).isFalse();
        assertThat(PayAll.isValidPlayerName(".ab")).isFalse();
        assertThat(PayAll.isValidPlayerName(".thiNameIsWayTooLong17")).isFalse();
        assertThat(PayAll.isValidPlayerName("all")).isFalse();
        assertThat(PayAll.isValidPlayerName("everyone")).isFalse();
        assertThat(PayAll.isValidPlayerName("@a")).isFalse();
        assertThat(PayAll.isValidPlayerName("*")).isFalse();
        assertThat(PayAll.isValidPlayerName("***")).isFalse();
        assertThat(PayAll.isValidPlayerName("has space")).isFalse();
        assertThat(PayAll.isValidPlayerName("")).isFalse();
        assertThat(PayAll.isValidPlayerName(null)).isFalse();
    }

    @Test
    void colorCodesAreCleanedBeforeValidation() {
        assertThat(PayAll.cleanName("\u00a7aSteve\u00a7r")).isEqualTo("Steve");
        assertThat(PayAll.isValidPlayerName(PayAll.cleanName("\u00a7bNotch"))).isTrue();
    }

    @Test
    void thePrefixListCoversBlankLettersDigitsUnderscoreAndDot() {
        assertThat(PayAll.SCAN_PREFIXES).hasSize(39);
        assertThat(PayAll.SCAN_PREFIXES[0]).isEmpty();
        assertThat(PayAll.SCAN_PREFIXES).contains("a", "z", "0", "9", "_", ".");
    }

    @Test
    void theStartLineDescribesTheRange() {
        assertThat(PayAll.describe(PayAll.Range.ok(500, 500), 500, 500)).isEqualTo("500");
        assertThat(PayAll.describe(PayAll.Range.ok(33, 166), 33, 166)).isEqualTo("33-166");
    }
}
