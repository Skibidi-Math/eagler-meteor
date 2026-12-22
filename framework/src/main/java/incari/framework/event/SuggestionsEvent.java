package incari.framework.event;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The server's answer to a command-completion (tab-complete) request, as {@link
 * Events#SUGGESTIONS} hands it to listeners. One object, reused every answer: listeners read it
 * during the call and keep no reference. The names are what the server offered, in the order it
 * offered them, with nothing cleaned up - the listeners validate.
 */
public final class SuggestionsEvent {

    private int id;
    private @Nullable List<String> names;

    /** The game's side: fills the carrier for this answer. */
    public void reset(int id, @Nullable List<String> names) {
        this.id = id;
        this.names = names;
    }

    /** The id the client put in its request, or -1 when the answer wasn't asked for. */
    public int id() {
        return id;
    }

    /** The names the server suggested, or null when the packet carried no entries. */
    public @Nullable List<String> names() {
        return names;
    }
}
