package meteorport.features.nameprotect;

import incari.framework.event.ChatEvent;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * NameProtect: hides your player name in chat.
 *
 * <p>Messages coming from the server, and the ones you send, have your name swapped for the
 * setting's stand-in before they're shown or sent, Meteor's client-side name replacement. The
 * skin-protect setting stands by: making other players render as Steve needs the client's skin
 * layer (docs/meteor/PATCHES.md, P-44 session and skin access), which also owns reading the
 * session's username automatically — until then the username setting must match your in-game
 * name.
 */
public final class NameProtect extends MeteorModule {

    private final BooleanSetting nameProtect =
            settings().bool("name-protect", "Name protect", true).describedAs("Hides your name in chat.");
    private final StringSetting username = settings()
            .add(new StringSetting("username", "Your username", ""))
            .describedAs("The name to hide; filled automatically once the session hook (P-44) lands.");
    private final StringSetting name = settings()
            .add(new StringSetting("name", "Replacement name", "seasnail"))
            .describedAs("What your name shows as instead.");
    private final BooleanSetting skinProtect = settings()
            .bool("skin-protect", "Skin protect", true)
            .describedAs("Makes players render as Steve once the skin hook (P-44) lands.");

    public NameProtect() {
        super("nameprotect", "Name Protect", "Hide your player name in chat.", MeteorCategory.PLAYER);
        on(Events.CHAT_RECEIVE, this::onChatReceive);
        on(Events.CHAT_SEND, this::onChatSend);
    }

    private void onChatReceive(ChatEvent chat) {
        String replaced = replace(chat.message());
        if (!replaced.equals(chat.message())) {
            chat.setMessage(replaced);
        }
    }

    // Meteor replaces the name client-side only; the real name must go out, so the
    // outgoing message is left untouched here (the facade's chat lines are replaced on
    // receive, which covers the visible history).
    private void onChatSend(ChatEvent chat) {}

    /** The text with the username swapped out, or the text as it came. */
    private String replace(String text) {
        if (!isEnabled() || !nameProtect.get() || text == null || text.isEmpty()) {
            return text;
        }
        String hide = username.get();
        String standIn = name.get();
        if (hide.isEmpty() || standIn.equals(hide)) {
            return text;
        }
        return text.replace(hide, standIn);
    }

    /** Whether other players' skins should be hidden; the adapter reads this once P-44 lands. */
    public boolean skinProtect() {
        return isEnabled() && skinProtect.get();
    }
}
