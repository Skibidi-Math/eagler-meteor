package incari.client.startup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** {@link UnihexReader} reads every glyph of the game's Unicode font as the game's reader does. */
class UnihexReaderTest {

    /** Where {@code ./incari assets} keeps the game's Unicode font. */
    private static final Path UNIFONT = Path.of(
            System.getProperty("incari.repoRoot", "."),
            "work/cache/assets/objects/cc/ccd5ac4767ce0a9c71d1dd62f2dc25449789b5dd");

    private record Glyph(int codepoint, UnihexProvider.LineData lines) {}

    @Test
    void readsTheFontAsTheGameDoes() throws Exception {
        Assumptions.assumeTrue(Files.isRegularFile(UNIFONT), "needs ./incari assets");
        int glyphs = 0;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(UNIFONT))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.getName().endsWith(".hex")) {
                    continue;
                }
                byte[] file = zip.readAllBytes();
                List<Glyph> expected = games(new ByteArrayInputStream(file));
                List<Glyph> actual = new ArrayList<>();
                // A trickling stream, so lines are split across reads.
                UnihexReader.read(new Trickle(file), (codepoint, lines) -> actual.add(new Glyph(codepoint, lines)));
                assertThat(actual).hasSameSizeAs(expected);
                for (int i = 0; i < expected.size(); i++) {
                    Glyph want = expected.get(i);
                    Glyph got = actual.get(i);
                    assertThat(got.codepoint()).isEqualTo(want.codepoint());
                    assertThat(got.lines().bitWidth())
                            .as("width of %x", want.codepoint())
                            .isEqualTo(want.lines().bitWidth());
                    for (int line = 0; line < 16; line++) {
                        assertThat(got.lines().line(line))
                                .as("line %d of %x", line, want.codepoint())
                                .isEqualTo(want.lines().line(line));
                    }
                    assertThat(got.lines().calculateWidth())
                            .isEqualTo(want.lines().calculateWidth());
                }
                glyphs += expected.size();
            }
        }
        assertThat(glyphs).isGreaterThan(50_000);
    }

    @Test
    void everyWidthAndALastLineWithoutANewline() throws Exception {
        String text = "0041:" + "18".repeat(16) + "\n"
                + "4E00:" + "8001".repeat(16) + "\n"
                + "1F600:" + "C00003".repeat(16) + "\n"
                + "10FFFD:" + "F000000F".repeat(16);
        byte[] file = text.getBytes(StandardCharsets.US_ASCII);
        List<Glyph> expected = games(new ByteArrayInputStream(file));
        List<Glyph> actual = new ArrayList<>();
        UnihexReader.read(
                new ByteArrayInputStream(file), (codepoint, lines) -> actual.add(new Glyph(codepoint, lines)));
        assertThat(actual).hasSize(4);
        for (int i = 0; i < 4; i++) {
            assertThat(actual.get(i).codepoint()).isEqualTo(expected.get(i).codepoint());
            assertThat(actual.get(i).lines().bitWidth())
                    .isEqualTo(expected.get(i).lines().bitWidth());
            for (int line = 0; line < 16; line++) {
                assertThat(actual.get(i).lines().line(line))
                        .isEqualTo(expected.get(i).lines().line(line));
            }
        }
    }

    @Test
    void malformedLinesFailAsTheGamesDo() {
        for (String bad : List.of(
                "41:" + "18".repeat(16) + "\n",
                "0041:" + "18".repeat(15) + "\n",
                "0041:" + "1g".repeat(16) + "\n",
                "0041" + "18".repeat(16) + "\n")) {
            byte[] file = bad.getBytes(StandardCharsets.US_ASCII);
            assertThatThrownBy(() -> games(new ByteArrayInputStream(file)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> UnihexReader.read(new ByteArrayInputStream(file), (codepoint, lines) -> {}))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** The game's own reader's glyphs. */
    private static List<Glyph> games(InputStream input) throws Exception {
        Method read = UnihexProvider.class.getDeclaredMethod(
                "readFromStream", InputStream.class, UnihexProvider.ReaderOutput.class);
        read.setAccessible(true);
        List<Glyph> glyphs = new ArrayList<>();
        UnihexProvider.ReaderOutput output = (codepoint, lines) -> glyphs.add(new Glyph(codepoint, lines));
        try {
            read.invoke(null, input, output);
        } catch (InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
        return glyphs;
    }

    /** A stream that gives at most 1000 bytes a read. */
    private static final class Trickle extends ByteArrayInputStream {
        Trickle(byte[] bytes) {
            super(bytes);
        }

        @Override
        public synchronized int read(byte[] b, int off, int len) {
            return super.read(b, off, Math.min(len, 1000));
        }
    }
}
