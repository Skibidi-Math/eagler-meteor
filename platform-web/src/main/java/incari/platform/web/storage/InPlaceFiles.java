package incari.platform.web.storage;

/**
 * Which stored files stay where they are instead of being loaded into memory (ADR 0041): a world's
 * region files ({@code .mca}, and {@code .mcc} for a chunk too large for its region), the files
 * that grow with how much of a world has been explored; replays ({@code .ireplay}, ADR 0078),
 * which grow with how long one plays; and kept caches ({@code .bin} in {@value #CACHE}, such as
 * the mesher's 11 MB of tables), read once a start. The page knows them by their size alone and
 * reads one only when something opens it: a cache whole for each read-only open, without keeping
 * it; a replay a block at a time. Singleplayer's server in a worker reads and writes region files
 * in the origin private file system with synchronous access handles. The storage worker applies
 * the same rules ({@code storage-worker.js}, told them at {@code open}: {@link #WITHIN},
 * {@link #CACHE} and {@link #REPLAYS} and their suffixes, {@link BrowserStore}).
 */
final class InPlaceFiles {

    /** A world's files are inside a folder of this name. */
    static final String WITHIN = "/saves/";

    /** Kept caches are inside a folder of this name. */
    static final String CACHE = "/incari/cache/";

    /** Replays are inside a folder of this name. */
    static final String REPLAYS = "/replays/";

    /** A replay's file name ends so. */
    static final String REPLAY = ".ireplay";

    private InPlaceFiles() {}

    /** Whether the file at {@code path} is kept in place. */
    static boolean matches(String path) {
        return (path.contains(WITHIN) && (path.endsWith(".mca") || path.endsWith(".mcc")))
                || readEachTime(path)
                || streamed(path);
    }

    /**
     * Whether the page reads the in-place file at {@code path} whole for each read-only open,
     * instead of keeping it in the tree from its first open: a cache, read once a start.
     */
    static boolean readEachTime(String path) {
        return path.contains(CACHE) && path.endsWith(".bin");
    }

    /**
     * Whether the page reads the in-place file at {@code path} a block at a time when it opens it to
     * read, instead of whole: a replay, read from front to back while it's watched, and big. A region
     * file is read whole (its reads jump about, and the server on the page writes it).
     */
    static boolean streamed(String path) {
        return path.contains(REPLAYS) && path.endsWith(REPLAY);
    }
}
