package meteorport.features.serveralerts;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


class ServerAlertsTest {

    @Test
    void theModsListedHostsMatchThemselves() {
        assertThat(ServerAlerts.lookup("donutsmp.net")).isNotNull();
        assertThat(ServerAlerts.lookup("cytooxien.net")).isNotNull();
        assertThat(ServerAlerts.lookup("play.enchantedmc.net")).isNotNull();
    }

    @Test
    void theFlagNamesWhatTheListSays() {
        ServerAlerts.Flag flag = ServerAlerts.lookup("cytooxien.net");
        assertThat(flag).isNotNull();
        assertThat(flag.exploits()).contains("Translation Key");
        assertThat(flag.exploits()).contains("Fingerprinting");
    }

    @Test
    void aSubdomainMatchesEitherWay() {
        assertThat(ServerAlerts.lookup("www.donutsmp.net")).isNotNull();
        assertThat(ServerAlerts.lookup("mc.donutsmp.net:25565")).isNotNull();
    }

    @Test
    void anUnlistedHostPasses() {
        assertThat(ServerAlerts.lookup("hypixel.net")).isNull();
        assertThat(ServerAlerts.lookup("")).isNull();
    }

    @Test
    void thePortAndTheCaseStripAway() {
        assertThat(ServerAlerts.normalise("DONUTSMP.NET:25565")).isEqualTo("donutsmp.net");
        assertThat(ServerAlerts.normalise("donutsmp.net")).isEqualTo("donutsmp.net");
    }
}
