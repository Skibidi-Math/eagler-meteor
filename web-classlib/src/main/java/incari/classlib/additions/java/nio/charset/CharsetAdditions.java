package incari.classlib.additions.java.nio.charset;

import incari.classlib.Replaces;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.StandardCharsets;
import java.nio.charset.UnsupportedCharsetException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * {@code Charset.forName} with the JDK's aliases. TeaVM finds its six charsets only by their
 * canonical names, so {@code "ISO_8859_1"}, the name 26.3's login handshake hashes the server id
 * with, threw: every online-mode server failed with "Protocol error" in the browser (issue #47).
 * The aliases are the JDK's documented ones for the charsets TeaVM has.
 */
public final class CharsetAdditions {

    private static final Map<String, Charset> BY_NAME = new HashMap<>();

    static {
        add(StandardCharsets.UTF_8, "UTF-8", "UTF8", "unicode-1-1-utf-8");
        add(
                StandardCharsets.US_ASCII,
                "US-ASCII",
                "ASCII",
                "US_ASCII",
                "iso-ir-6",
                "ANSI_X3.4-1986",
                "ISO_646.irv:1991",
                "ISO646-US",
                "us",
                "IBM367",
                "cp367",
                "csASCII",
                "default",
                "646",
                "iso_646.irv:1983",
                "ANSI_X3.4-1968",
                "ascii7");
        add(
                StandardCharsets.ISO_8859_1,
                "ISO-8859-1",
                "ISO8859_1",
                "ISO_8859_1",
                "ISO_8859-1",
                "ISO8859-1",
                "8859_1",
                "ISO_8859-1:1987",
                "iso-ir-100",
                "latin1",
                "l1",
                "IBM819",
                "IBM-819",
                "cp819",
                "819",
                "csISOLatin1");
        add(StandardCharsets.UTF_16, "UTF-16", "UTF_16", "utf16", "unicode", "UnicodeBig");
        add(StandardCharsets.UTF_16BE, "UTF-16BE", "UTF_16BE", "ISO-10646-UCS-2", "X-UTF-16BE", "UnicodeBigUnmarked");
        add(StandardCharsets.UTF_16LE, "UTF-16LE", "UTF_16LE", "X-UTF-16LE", "UnicodeLittleUnmarked");
    }

    private CharsetAdditions() {}

    private static void add(Charset charset, String... names) {
        for (String name : names) {
            BY_NAME.put(name.toUpperCase(Locale.ROOT), charset);
        }
    }

    /** The charset of this name or alias, case ignored. */
    @Replaces
    public static Charset forName(String charsetName) {
        Charset charset = lookup(charsetName);
        if (charset == null) {
            throw new UnsupportedCharsetException(charsetName);
        }
        return charset;
    }

    /** The charset of this name or alias, or {@code fallback} if there's none here. */
    public static @Nullable Charset forName(String charsetName, @Nullable Charset fallback) {
        Charset charset = lookup(charsetName);
        return charset != null ? charset : fallback;
    }

    public static boolean isSupported(String charsetName) {
        return lookup(charsetName) != null;
    }

    private static @Nullable Charset lookup(String charsetName) {
        if (charsetName == null) {
            throw new IllegalArgumentException("Null charset name");
        }
        checkName(charsetName);
        return BY_NAME.get(charsetName.toUpperCase(Locale.ROOT));
    }

    /** A legal name: letters, digits and {@code - + : _ .}, starting with a letter or digit. */
    private static void checkName(String name) {
        if (name.isEmpty()) {
            throw new IllegalCharsetNameException(name);
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean letterOrDigit = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
            if (!letterOrDigit && (i == 0 || "-+:_.".indexOf(c) < 0)) {
                throw new IllegalCharsetNameException(name);
            }
        }
    }
}
