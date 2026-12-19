package incari.classlib.additions.java.util.stream;

import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** {@code java.util.stream.Stream} methods TeaVM lacks (26.4's {@code /attribute} suggestions use one). */
public final class StreamAdditions {

    private StreamAdditions() {}

    /** A stream of {@code value}, or an empty one if it's null. */
    public static <T> Stream<T> ofNullable(@Nullable T value) {
        return value == null ? Stream.empty() : Stream.of(value);
    }
}
