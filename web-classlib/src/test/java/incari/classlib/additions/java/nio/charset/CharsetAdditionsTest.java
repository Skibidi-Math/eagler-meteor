package incari.classlib.additions.java.nio.charset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.StandardCharsets;
import java.nio.charset.UnsupportedCharsetException;
import org.junit.jupiter.api.Test;

/** Checks {@link CharsetAdditions} against the JDK's {@link Charset#forName}. */
class CharsetAdditionsTest {

    @Test
    void findsTheNamesTheGameAndItsLibrariesUse() {
        // 26.3's Crypt.digestData: serverId.getBytes("ISO_8859_1").
        assertThat(CharsetAdditions.forName("ISO_8859_1")).isEqualTo(StandardCharsets.ISO_8859_1);
        assertThat(CharsetAdditions.forName("utf8")).isEqualTo(StandardCharsets.UTF_8);
        assertThat(CharsetAdditions.forName("ASCII")).isEqualTo(StandardCharsets.US_ASCII);
        assertThat(CharsetAdditions.forName("UTF-16le")).isEqualTo(StandardCharsets.UTF_16LE);
    }

    @Test
    void everyNameMeansWhatItMeansToTheJdk() {
        String[] names = {
            "UTF-8",
            "UTF8",
            "unicode-1-1-utf-8",
            "US-ASCII",
            "ASCII",
            "us",
            "cp367",
            "646",
            "ISO-8859-1",
            "ISO8859_1",
            "ISO_8859_1",
            "8859_1",
            "latin1",
            "l1",
            "cp819",
            "csISOLatin1",
            "UTF-16",
            "UTF_16",
            "unicode",
            "UnicodeBig",
            "UTF-16BE",
            "X-UTF-16BE",
            "UnicodeBigUnmarked",
            "UTF-16LE",
            "X-UTF-16LE",
            "UnicodeLittleUnmarked"
        };
        for (String name : names) {
            assertThat(CharsetAdditions.forName(name)).as(name).isEqualTo(Charset.forName(name));
            assertThat(CharsetAdditions.forName(name.toLowerCase(java.util.Locale.ROOT)))
                    .as(name)
                    .isEqualTo(Charset.forName(name));
            assertThat(CharsetAdditions.isSupported(name)).as(name).isTrue();
        }
    }

    @Test
    void refusesWhatTheJdkRefuses() {
        assertThatThrownBy(() -> CharsetAdditions.forName("windows-1252"))
                .isInstanceOf(UnsupportedCharsetException.class);
        assertThat(CharsetAdditions.isSupported("no-such-charset")).isFalse();
        assertThat(CharsetAdditions.forName("no-such-charset", StandardCharsets.UTF_8))
                .isEqualTo(StandardCharsets.UTF_8);
        for (String name : new String[] {"", "-utf8", "utf 8", "utf/8"}) {
            assertThatThrownBy(() -> CharsetAdditions.forName(name))
                    .as(name)
                    .isInstanceOf(IllegalCharsetNameException.class);
            assertThatThrownBy(() -> Charset.forName(name)).as(name).isInstanceOf(IllegalCharsetNameException.class);
        }
    }
}
