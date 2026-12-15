package incari.framework.event;

/** Receives {@link Events#CHAT_RECEIVE} and {@link Events#CHAT_SEND}. */
@FunctionalInterface
public interface ChatListener {

    /** A chat message on its way in or out. */
    void onChat(ChatEvent chat);
}
