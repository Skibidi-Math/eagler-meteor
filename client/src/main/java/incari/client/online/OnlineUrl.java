package incari.client.online;

/** The online service's built-in address. The page's {@code ?online=} and the desktop's
 *  {@code -Dincari.online.url} replace it for testing against a local service
 *  (docs/self-hosting.md, ADR 0058). */
final class OnlineUrl {

    /** The hosted service (docs/self-hosting.md). An empty override turns accounts off. */
    static final String BUILT_IN = "wss://backend.incariclient.org/v1/ws";

    private OnlineUrl() {}
}
