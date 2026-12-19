package incari.tools.survey;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LeftOutHidingLoaderTest {

    @TempDir
    Path dir;

    @Test
    void hidesLeftOutClassFilesInTheJarsButNotTheirStubs() throws Exception {
        Path jar = dir.resolve("client.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String name :
                    new String[] {"game/upload/Uploader.class", "game/upload/Stubbed.class", "game/Screen.class"}) {
                out.putNextEntry(new JarEntry(name));
                out.write(new byte[] {(byte) 0xCA, (byte) 0xFE});
                out.closeEntry();
            }
        }
        Path stubs = Files.createDirectories(dir.resolve("stubs"));
        Files.createDirectories(stubs.resolve("game/upload"));
        Files.write(stubs.resolve("game/upload/Stubbed.class"), new byte[] {1});

        SurveyRules rules = SurveyRules.parse(java.util.List.of("absent game.upload.**  Upload"), "r");
        Origins origins = new Origins(Map.of(jar, Origins.MINECRAFT), getClass().getClassLoader(), rules::isAbsent);
        assertThat(origins.of("game.upload.Uploader")).isEqualTo(Origins.ABSENT);
        assertThat(origins.isApp("game.upload.Uploader")).isFalse();
        assertThat(origins.of("game.Screen")).isEqualTo(Origins.MINECRAFT);

        URL[] urls = {jar.toUri().toURL(), stubs.toUri().toURL()};
        try (LeftOutHidingLoader loader =
                new LeftOutHidingLoader(urls, null, origins, stubs.toUri().toURL())) {
            assertThat(loader.getResource("game/Screen.class")).isNotNull();
            assertThat(loader.getResource("game/upload/Uploader.class")).isNull();
            assertThat(loader.getResourceAsStream("game/upload/Uploader.class")).isNull();
            assertThat(Collections.list(loader.getResources("game/upload/Uploader.class")))
                    .isEmpty();
            URL stub = loader.getResource("game/upload/Stubbed.class");
            assertThat(stub).isNotNull();
            assertThat(stub.getProtocol()).isEqualTo("file");
        }
        try (LeftOutHidingLoader loader = new LeftOutHidingLoader(urls, null, origins, null)) {
            assertThat(loader.getResource("game/upload/Stubbed.class")).isNull();
        }
    }
}
