package incari.framework.event;

/**
 * A chat message on its way in or out, as {@link Events#CHAT_RECEIVE} and {@link Events#CHAT_SEND}
 * hand it to listeners. One object per direction, reused: listeners read and change it during the
 * call and keep no reference.
 */
public final class ChatEvent {

    private String message = "";
    private boolean cancelled;

    /** The game's side: fills the carrier for this message. */
    public void reset(String message) {
        this.message = message;
        this.cancelled = false;
    }

    /** The message: what the server sent, or what the player typed. */
    public String message() {
        return message;
    }

    /** Replaces the message the game shows or sends. */
    public void setMessage(String message) {
        this.message = message == null ? "" : message;
    }

    /** Whether a listener cancelled the message: it isn't shown, or isn't sent. */
    public boolean isCancelled() {
        return cancelled;
    }

    /** Cancels the message. */
    public void cancel() {
        cancelled = true;
    }
}
