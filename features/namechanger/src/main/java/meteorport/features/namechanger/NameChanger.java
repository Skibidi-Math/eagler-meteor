package meteorport.features.namechanger;

import incari.framework.event.ChatEvent;
import incari.framework.event.ChatListener;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;

/**
 * Name Changer: changes your displayed name, DupersUnited's NameChanger.
 *
 * <p>The mod rewrites every rendered string that names you: your name becomes the nickname (or a
 * censored form), in the tab list, above heads, and in chat. The port's hook is the chat's
 * receive path ({@link Events#CHAT_RECEIVE}): incoming lines that name you show the nickname
 * instead. The tab list and the name tags live in the render layer the port has no hook into yet
 * (PATCHES P-44, the session/skin read the game's own NameProtect waits on too), so those stay
 * the server's name until that hook lands.
 *
 * <p>{@code Censor} keeps the first two letters and stars the rest, the mod's rule; {@code &} in
 * the nickname becomes {@code §} (the mod's rewrite); {@code OnlyIngame} rewrites only while a
 * world is joined.
 */
public final class NameChanger extends MeteorModule {

    private final StringSetting nickname = settings()
            .add(new StringSetting("name", "Name", "Duper"))
            .describedAs("The name the rewritten chat shows.");
    private final BooleanSetting censor = settings()
            .bool("censor", "Censor", false)
            .describedAs("Keeps the first two letters of your name and stars the rest instead.");
    private final BooleanSetting onlyIngame = settings()
            .bool("only-ingame", "OnlyIngame", false)
            .describedAs("Rewrites only while a world is joined.");

    /** The session name, captured the module enables (the mod's onEnable). */
    private String username = "";

    public NameChanger() {
        super("namechanger", "Name Changer", "Changes your displayed name", MeteorCategory.RENDER);
        on(Events.CHAT_RECEIVE, (ChatListener) this::onChat);
    }

    @Override
    protected void onEnable() {
        MeteorGame game = meteor();
        username = game != null && game.self() != null ? game.self().name() : "";
    }

    private void onChat(ChatEvent chat) {
        if (username.isEmpty()) {
            MeteorGame game = meteor();
            if (game != null && game.self() != null) {
                username = game.self().name();
            }
        }
        if (onlyIngame.get()) {
            MeteorGame game = meteor();
            if (game == null || game.self() == null) {
                return;
            }
        }
        String replaced = replaceName(chat.message());
        if (!replaced.equals(chat.message())) {
            chat.setMessage(replaced);
        }
    }

    /** The mod's rewrite: the censored form or the nickname, over the session name. */
    String replaceName(String string) {
        return apply(string, username, nickname.get(), censor.get(), isEnabled());
    }

    /** The rewrite itself, the mod's replaceName, as one pure function. */
    static String apply(String string, String username, String nick, boolean censor, boolean enabled) {
        if (string != null && enabled && username != null && !username.isEmpty()) {
            if (censor) {
                if (username.length() <= 2) {
                    return string;
                }
                String censored = username.substring(0, 2) + "*".repeat(username.length() - 2);
                return string.replace(username, censored);
            }
            String named = nick.replace("&", "\u00a7");
            return string.replace(username, named);
        }
        return string == null ? "" : string;
    }
}
