package incari.framework.event;

/** Receives {@link Events#SUGGESTIONS}. */
@FunctionalInterface
public interface SuggestionsListener {

    /** The server's answer to a command-completion request. */
    void onSuggestions(SuggestionsEvent event);
}
