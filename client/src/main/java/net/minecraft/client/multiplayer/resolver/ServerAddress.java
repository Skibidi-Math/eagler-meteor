package net.minecraft.client.multiplayer.resolver;

import com.google.common.net.HostAndPort;
import com.mojang.logging.LogUtils;
import incari.net.WebSocketUrl;
import java.net.IDN;
import java.net.InetSocketAddress;
import net.minecraft.network.QueryProperties;
import net.minecraft.network.ServerConnectionDetails;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Incari's replacement for the game's server address (patches/classes.txt): what a player types
 * in the server list, either {@code host[:port]} for a TCP server, as in vanilla, or a {@code
 * ws://} / {@code wss://} URL for a server reached through a WebSocket (ADR 0009), which is the
 * only kind a browser can join. The game's API is unchanged; {@link #webSocketUrl} is new.
 *
 * <p>A TCP address may carry query properties, as the game's does: {@code host[:port]?a=b&c}, and
 * {@code id@host} for the {@code _id} property. They travel to the server in the handshake. A
 * WebSocket URL's own query string stays part of the URL; it carries no properties.
 */
public final class ServerAddress {

    /** What separates an id from the host: {@code id@host}. */
    public static final char USER_SEPARATOR = '@';

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int DEFAULT_PORT = 25565;
    private static final ServerAddress INVALID =
            new ServerAddress("server.invalid", DEFAULT_PORT, QueryProperties.EMPTY);

    /** The TCP host and port; for a WebSocket address, the URL's, kept for the game's callers. */
    private final HostAndPort hostAndPort;

    private final @Nullable WebSocketUrl webSocket;

    /** Sent to the server in the handshake; always empty for a WebSocket address. */
    private final QueryProperties properties;

    /**
     * A TCP host and port, or, if {@code host} is a WebSocket URL, that URL (whose own port wins,
     * and which takes no properties). A server's transfer packet names its target this way, so a
     * server can send a browser to another WebSocket server.
     */
    public ServerAddress(final String host, final int port, final QueryProperties properties) {
        WebSocketUrl url = WebSocketUrl.tryParse(host);
        this.hostAndPort =
                url == null ? HostAndPort.fromParts(host, port) : HostAndPort.fromParts(url.host(), url.port());
        this.webSocket = url;
        this.properties = url == null ? properties : QueryProperties.EMPTY;
    }

    private ServerAddress(final HostAndPort hostAndPort, final QueryProperties properties) {
        this.hostAndPort = hostAndPort;
        this.webSocket = null;
        this.properties = properties;
    }

    private ServerAddress(final WebSocketUrl url) {
        this.hostAndPort = HostAndPort.fromParts(url.host(), url.port());
        this.webSocket = url;
        this.properties = QueryProperties.EMPTY;
    }

    /**
     * The host in ASCII form (IDNA applied), or "" if it can't be. For a WebSocket address, the
     * URL's host.
     */
    public String getHost() {
        String host = this.hostAndPort.getHost();
        if (isAscii(host)) {
            // What IDNA would return for it anyway; and java.net.IDN isn't in the browser build.
            return host;
        }
        try {
            return IDN.toASCII(host);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    public int getPort() {
        return this.hostAndPort.getPort();
    }

    /** The WebSocket URL this address names, or null for a TCP address. */
    public @Nullable WebSocketUrl webSocketUrl() {
        return this.webSocket;
    }

    /** Sent to the server in the handshake (empty for a WebSocket address). */
    public QueryProperties getProperties() {
        return properties;
    }

    /** What the handshake tells the server: the address as typed, where it resolved, the properties. */
    public ServerConnectionDetails createConnectionDetails(final InetSocketAddress resolvedAddress) {
        String typedHost = hostAndPort.getHost();
        int typedPort = hostAndPort.getPort();
        return ServerConnectionDetails.remoteConnection(typedHost, typedPort, resolvedAddress, properties);
    }

    /** This address's properties at another host and port: where a server redirects the player. */
    public ServerAddress withHostAndPort(final String host, final int port) {
        return new ServerAddress(host, port, properties);
    }

    /** Reads an address as typed; an address that can't be read becomes a harmless invalid one. */
    public static ServerAddress parseString(final @Nullable String input) {
        if (input == null) {
            return INVALID;
        }
        if (WebSocketUrl.isWebSocketUrl(input)) {
            try {
                return new ServerAddress(WebSocketUrl.parse(input));
            } catch (IllegalArgumentException e) {
                LOGGER.info("Failed to parse WebSocket address {}: {}", input, e.getMessage());
                return INVALID;
            }
        }
        try {
            String rest = input;
            QueryProperties properties = QueryProperties.EMPTY;
            int query = rest.lastIndexOf('?');
            if (query >= 0) {
                properties = QueryProperties.fromString(rest.substring(query + 1));
                rest = rest.substring(0, query);
            }
            int user = rest.indexOf(USER_SEPARATOR);
            if (user >= 0) {
                properties = properties.with(ServerConnectionDetails.KEY_ID, rest.substring(0, user));
                rest = rest.substring(user + 1);
            }
            HostAndPort parsed = HostAndPort.fromString(rest).withDefaultPort(DEFAULT_PORT);
            if (parsed.getHost().isEmpty()) {
                return INVALID;
            }
            return new ServerAddress(parsed, properties.forceParse());
        } catch (IllegalArgumentException e) {
            LOGGER.info("Failed to parse URL {}", input, e);
            return INVALID;
        }
    }

    /** Whether the server list should accept {@code input} as an address. */
    public static boolean isValidAddress(final String input) {
        ServerAddress parsed = parseString(input);
        return parsed != INVALID && !parsed.getHost().isEmpty();
    }

    /** A port number as typed, or the default port if it isn't one. */
    public static int parsePort(final String str) {
        try {
            return Integer.parseInt(str.trim());
        } catch (NumberFormatException e) {
            return DEFAULT_PORT;
        }
    }

    private static boolean isAscii(final String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) > 0x7F) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        if (this.webSocket != null) {
            return this.webSocket.toString();
        }
        return this.properties.isEmpty() ? this.hostAndPort.toString() : this.hostAndPort + "?" + this.properties;
    }

    @Override
    public boolean equals(final @Nullable Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ServerAddress that)) {
            return false;
        }
        return this.webSocket != null
                ? this.webSocket.equals(that.webSocket)
                : that.webSocket == null
                        && this.hostAndPort.equals(that.hostAndPort)
                        && this.properties.equals(that.properties);
    }

    @Override
    public int hashCode() {
        return this.webSocket != null
                ? this.webSocket.hashCode()
                : 31 * this.hostAndPort.hashCode() + this.properties.hashCode();
    }
}
