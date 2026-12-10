package incari.client.startup;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import net.minecraft.client.gui.font.providers.UnihexProvider;

/**
 * Reads a {@code .hex} file of the game's Unicode font (Unifont), giving each glyph's lines as the
 * game's reader does. The game reads its 271,000 lines a byte at a time, each byte through a
 * buffered stream's {@code read()} into a growing list, and decodes each hex digit through a
 * switch: about 4% of a warm start in the browser. Here the file is read in blocks and each line
 * decoded where it lies, with a table.
 *
 * <p>The lines come out as the game's records give them: the glyph's bits at the top of each int,
 * 8, 16, 24 or 32 of them. A malformed line fails as the game's reader fails.
 *
 * <p>Runs on the resource reload's thread.
 */
public final class UnihexReader {

    /** Each byte's hex value, or -1. Upper case only, as the game reads it. */
    private static final byte[] HEX = new byte[256];

    static {
        Arrays.fill(HEX, (byte) -1);
        for (int digit = 0; digit < 10; digit++) {
            HEX['0' + digit] = (byte) digit;
        }
        for (int digit = 0; digit < 6; digit++) {
            HEX['A' + digit] = (byte) (10 + digit);
        }
    }

    private UnihexReader() {}

    /** Hook ({@code UnihexProvider.Definition.loadData}): every glyph in {@code input}, in order, to {@code output}. */
    public static void read(InputStream input, UnihexProvider.ReaderOutput output) throws IOException {
        byte[] buffer = new byte[1 << 16];
        int start = 0;
        int end = 0;
        int line = 0;
        int scanned = 0;
        while (true) {
            int newline = indexOf(buffer, Math.max(start, scanned), end, (byte) '\n');
            if (newline >= 0) {
                parse(buffer, start, newline, line++, output);
                start = newline + 1;
                scanned = start;
                continue;
            }
            scanned = end;
            if (start > 0) {
                System.arraycopy(buffer, start, buffer, 0, end - start);
                end -= start;
                scanned -= start;
                start = 0;
            }
            if (end == buffer.length) {
                buffer = Arrays.copyOf(buffer, buffer.length * 2);
            }
            int read = input.read(buffer, end, buffer.length - end);
            if (read < 0) {
                if (end > start) {
                    // The last line, without a newline after it.
                    parse(buffer, start, end, line, output);
                }
                return;
            }
            end += read;
        }
    }

    private static int indexOf(byte[] bytes, int from, int to, byte value) {
        for (int i = from; i < to; i++) {
            if (bytes[i] == value) {
                return i;
            }
        }
        return -1;
    }

    /** One line, {@code bytes[from, to)}: a codepoint of 4 to 6 digits, a colon, the glyph's digits. */
    private static void parse(byte[] bytes, int from, int to, int line, UnihexProvider.ReaderOutput output) {
        int colon = indexOf(bytes, from, to, (byte) ':');
        int codepointDigits = colon - from;
        if (colon < 0 || codepointDigits < 4 || codepointDigits > 6) {
            throw new IllegalArgumentException(
                    "Invalid entry at line " + line + ": expected 4, 5 or 6 hex digits followed by a colon");
        }
        int codepoint = 0;
        for (int i = from; i < colon; i++) {
            codepoint = codepoint << 4 | digit(bytes[i], line);
        }
        int digits = to - colon - 1;
        if (digits != 32 && digits != 64 && digits != 96 && digits != 128) {
            throw new IllegalArgumentException("Invalid entry at line " + line
                    + ": expected hex number describing (8,16,24,32) x 16 bitmap, followed by a new line");
        }
        int width = digits / 4; // 16 lines, 4 bits a digit
        int lineDigits = width / 4;
        byte[] lines = new byte[16 * width / 8];
        int pos = colon + 1;
        int out = 0;
        for (int i = 0; i < 16; i++) {
            for (int b = 0; b < lineDigits; b += 2) {
                lines[out++] = (byte) (digit(bytes[pos], line) << 4 | digit(bytes[pos + 1], line));
                pos += 2;
            }
        }
        output.accept(codepoint, new Lines(lines, width));
    }

    private static int digit(byte b, int line) {
        int value = HEX[b & 0xFF];
        if (value < 0) {
            throw new IllegalArgumentException(
                    "Invalid entry at line " + line + ": expected hex digit, got " + (char) b);
        }
        return value;
    }

    /** A glyph's sixteen lines, {@code width / 8} bytes each, most significant first. */
    private record Lines(byte[] bytes, int bitWidth) implements UnihexProvider.LineData {
        @Override
        public int line(int index) {
            int lineBytes = bitWidth >> 3;
            int offset = index * lineBytes;
            int bits = 0;
            for (int b = 0; b < lineBytes; b++) {
                bits = bits << 8 | bytes[offset + b] & 0xFF;
            }
            return bits << (32 - bitWidth);
        }
    }
}
