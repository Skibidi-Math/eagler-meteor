package incari.client.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

// Each helper is its own lambda site on purpose.
@SuppressWarnings("UnnecessaryLambda")
class LambdasTest {

    private static Predicate<Object> fromSiteA() {
        return o -> true;
    }

    private static Predicate<Object> fromSiteB() {
        return o -> true;
    }

    @Test
    void theSameSiteMatches() {
        assertThat(Lambdas.sameSite(fromSiteA(), fromSiteA())).isTrue();
    }

    @Test
    void anotherSiteDoesNot() {
        assertThat(Lambdas.sameSite(fromSiteA(), fromSiteB())).isFalse();
        assertThat(Lambdas.sameSite(fromSiteA(), null)).isFalse();
        assertThat(Lambdas.sameSite(null, null)).isTrue();
    }

    @Test
    void anObjectOfAnotherClassDoesNot() {
        assertThat(Lambdas.sameSite("text", fromSiteA())).isFalse();
    }
}
