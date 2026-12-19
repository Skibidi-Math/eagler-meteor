package incari.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The hint a socket that never opened gets, for a plain ws:// server reached from an https page. */
class WebSocketNetworkTest {

    @Test
    void anHttpsPageReachingAPlainWsServerGetsTheBlockedHint() {
        assertThat(WebSocketNetwork.blockedHint("ws://127.0.0.1:8816/", "https:"))
                .contains("wss://");
    }

    @Test
    void aWssServerAndAnHttpPageGetNoHint() {
        assertThat(WebSocketNetwork.blockedHint("wss://backend.incariclient.org/v1/ws", "https:"))
                .isEmpty();
        assertThat(WebSocketNetwork.blockedHint("ws://127.0.0.1:8816/", "http:"))
                .isEmpty();
        assertThat(WebSocketNetwork.blockedHint("ws://127.0.0.1:8816/", "file:"))
                .isEmpty();
    }
}
