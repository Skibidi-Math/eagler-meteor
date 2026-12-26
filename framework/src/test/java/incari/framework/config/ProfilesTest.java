package incari.framework.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import incari.framework.Category;
import incari.framework.Module;
import incari.framework.setting.ColorSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import incari.framework.testing.TestGame;
import org.junit.jupiter.api.Test;

class ProfilesTest {

    static final class Sample extends Module {

        final IntSetting amount = settings().integer("amount", "Amount", 0, 10, 3);
        final ColorSetting color = settings().color("color", "Color", 0x112233);

        final StringSetting text = settings().add(new StringSetting("text", "Text", ""));

        Sample() {
            super("sample", "Sample", "For tests.", Category.UTILITY);
        }
    }

    @Test
    void aNewProfileStartsAsACopyAndSwitchingKeepsEach() {
        Sample sample = new Sample();
        TestGame game = new TestGame(sample);
        sample.amount.set(5);

        assertThat(game.system().createProfile("PvP")).isTrue();
        assertThat(game.system().activeProfile()).isEqualTo("PvP");
        assertThat(sample.amount.get()).isEqualTo(5);
        sample.amount.set(9);
        sample.setEnabled(true);

        assertThat(game.system().switchProfile("Default")).isTrue();
        assertThat(sample.amount.get()).isEqualTo(5);
        assertThat(sample.isEnabled()).isFalse();
        assertThat(game.system().switchProfile("pvp")).isTrue();
        assertThat(sample.amount.get()).isEqualTo(9);
        assertThat(sample.isEnabled()).isTrue();
        assertThat(game.system().profiles()).containsExactly("Default", "PvP");
    }

    @Test
    void textSettingsAreSavedAsTyped() {
        Sample sample = new Sample();
        TestGame game = new TestGame(sample);
        assertThat(ProfileCodec.setFromText(sample.text, "007")).isTrue();
        sample.setEnabled(true);
        game.system().flush();

        Sample again = new Sample();
        TestGame next = new TestGame(again);
        next.files.putAll(game.files);
        next.system().load();

        assertThat(again.text.get()).isEqualTo("007");
        assertThat(again.isEnabled()).isTrue();
    }

    @Test
    void namesAreCheckedAndUniqueWithoutCase() {
        TestGame game = new TestGame(new Sample());
        assertThat(game.system().createProfile("default")).isFalse();
        assertThat(game.system().createProfile("../escape")).isFalse();
        assertThat(game.system().createProfile(" padded")).isFalse();
        assertThat(game.system().createProfile("")).isFalse();
        assertThat(game.system().createProfile("Building 2")).isTrue();
        assertThat(Profiles.validName("A-b_c 9")).isTrue();
        assertThat(Profiles.validName("café")).isFalse();
        assertThat(Profiles.validName("1.8 PvP")).isTrue();
        assertThat(Profiles.validName("..")).isFalse();
        assertThat(Profiles.validName("a/b")).isFalse();
    }

    @Test
    void deletingTheActiveProfileMovesToTheFirstAndTheLastStays() {
        Sample sample = new Sample();
        TestGame game = new TestGame(sample);
        game.system().createProfile("PvP");
        sample.amount.set(1);
        game.system().flush();

        assertThat(game.system().deleteProfile("PvP")).isTrue();
        assertThat(game.system().activeProfile()).isEqualTo("Default");
        assertThat(sample.amount.get()).isEqualTo(3);
        assertThat(game.files).doesNotContainKey("profiles/PvP.json");
        assertThat(game.system().deleteProfile("Default")).isFalse();
    }

    @Test
    void theActiveProfileIsRememberedAcrossSessions() {
        Sample sample = new Sample();
        TestGame game = new TestGame(sample);
        game.system().createProfile("PvP");
        sample.amount.set(7);
        game.system().flush();

        Sample again = new Sample();
        TestGame next = new TestGame(again);
        next.files.putAll(game.files);
        next.system().load();

        assertThat(next.system().activeProfile()).isEqualTo("PvP");
        assertThat(again.amount.get()).isEqualTo(7);
    }

    @Test
    void modulesThisBuildLacksAreKeptAndBadValuesFallBackToDefaults() {
        Sample sample = new Sample();
        TestGame game = new TestGame(sample);
        game.files.put("profiles.json", "{\"active\": \"Default\", \"profiles\": [\"Default\"]}");
        game.files.put("profiles/Default.json", """
                {"format": 1, "modules": {
                  "sample": {"enabled": true, "settings": {"amount": "lots", "color": "#AABBCC"}},
                  "gone": {"enabled": true, "settings": {"x": 1}}
                }}
                """);
        game.system().load();

        assertThat(sample.isEnabled()).isTrue();
        assertThat(sample.amount.get()).isEqualTo(3);
        assertThat(sample.color.get()).isEqualTo(0xFFAABBCC);

        sample.amount.set(4);
        game.system().flush();
        assertThat(game.files.get("profiles/Default.json")).contains("\"gone\"", "\"x\": 1", "\"amount\": 4");
    }

    @Test
    void aBrokenFileIsReportedAndReadAsDefaults() {
        Sample sample = new Sample();
        TestGame game = new TestGame(sample);
        game.files.put("profiles/Default.json", "{not json");
        sample.amount.set(8);

        game.system().load();

        assertThat(sample.amount.get()).isEqualTo(3);
        assertThat(game.warnings).anyMatch(line -> line.contains("profiles/Default.json"));
        // Not overwritten until something changes.
        assertThat(game.files.get("profiles/Default.json")).isEqualTo("{not json");
    }

    @Test
    void colorsAreWrittenAsHex() {
        assertThat(ProfileCodec.colorText(0xFF00AA11)).isEqualTo("#FF00AA11");
        assertThat(ProfileCodec.colorText(0x0000000F)).isEqualTo("#0000000F");
        assertThat(ProfileCodec.parseColor("#00AA11")).isEqualTo(0xFF00AA11);
        assertThat(ProfileCodec.parseColor("#80000000")).isEqualTo(0x80000000);
        assertThat(ProfileCodec.parseColor("00AA11")).isNull();
        assertThat(ProfileCodec.parseColor("#GG0000")).isNull();
    }

    @Test
    void aFormatOneProfileForgetsReplaysOldRecordOnJoin() {
        JsonObject old = JsonParser.parseString("{\"format\":1,\"modules\":{\"replay\":{\"enabled\":true,"
                        + "\"settings\":{\"servers\":true,\"singleplayer\":true}}}}")
                .getAsJsonObject();
        JsonObject migrated = ProfileCodec.migrate(old);
        JsonObject settings =
                migrated.getAsJsonObject("modules").getAsJsonObject("replay").getAsJsonObject("settings");
        assertThat(settings.has("servers")).isFalse();
        assertThat(settings.get("singleplayer").getAsBoolean()).isTrue();
        assertThat(old.toString()).contains("\"servers\":true");

        // Format 2 is old now (its delaypackets toggle is dropped), but its replay value is kept.
        JsonObject two = JsonParser.parseString(
                        "{\"format\":2,\"modules\":{\"replay\":{\"settings\":{\"servers\":true}}}}")
                .getAsJsonObject();
        assertThat(ProfileCodec.migrate(two).toString()).contains("\"servers\":true");

        JsonObject current = JsonParser.parseString(
                        "{\"format\":3,\"modules\":{\"replay\":{\"settings\":{\"servers\":true}}}}")
                .getAsJsonObject();
        assertThat(ProfileCodec.migrate(current)).isSameAs(current);
    }

    @Test
    void aFormatTwoProfileForgetsDelayPacketsWipedBlinkKey() {
        // Format 2's load wiped the module's shipped F7 bind to none, and every profile saved
        // since carries that none; format 3 drops it so the shipped default lands.
        JsonObject old = JsonParser.parseString("{\"format\":2,\"modules\":{\"delaypackets\":"
                        + "{\"enabled\":false,\"settings\":{\"toggle\":\"none\",\"selective\":\"false\"}}}}")
                .getAsJsonObject();
        JsonObject migrated = ProfileCodec.migrate(old);
        JsonObject settings = migrated.getAsJsonObject("modules")
                .getAsJsonObject("delaypackets")
                .getAsJsonObject("settings");
        assertThat(settings.has("toggle")).isFalse();
        assertThat(settings.get("selective").getAsString()).isEqualTo("false");
        assertThat(old.toString()).contains("\"toggle\":\"none\"");

        JsonObject fresh = JsonParser.parseString(
                        "{\"format\":3,\"modules\":{\"delaypackets\":{\"settings\":{\"toggle\":\"none\"}}}}")
                .getAsJsonObject();
        assertThat(ProfileCodec.migrate(fresh)).isSameAs(fresh);
    }
}
