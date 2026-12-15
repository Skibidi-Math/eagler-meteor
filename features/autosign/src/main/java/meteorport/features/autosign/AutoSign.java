package meteorport.features.autosign;

import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Auto Sign: writes the same text on every sign you open.
 *
 * <p>Meteor remembers the four lines of the first sign you edit, then intercepts every sign
 * edit screen afterwards: it cancels the screen and sends a {@code ServerboundSignUpdatePacket}
 * with the remembered text at once. The port can see which screen is open, but a sign's edit
 * screen and its update packet are behind the sign-edit hook.
 *
 * <p>What needs the hook (docs/meteor/PATCHES.md, P-21; Meteor's
 * {@code AbstractSignEditScreenAccessor} plus the packet send): canceling the screen and
 * replaying the remembered lines. Until then the module fills nothing; the four line settings
 * below are what the replay will write. The settings screen doesn't render text settings yet
 * either, so the lines are edited through the profile config.
 */
public final class AutoSign extends MeteorModule {

    private final StringSetting line1 = settings().add(new StringSetting("text-1", "Line 1", ""));
    private final StringSetting line2 = settings().add(new StringSetting("text-2", "Line 2", ""));
    private final StringSetting line3 = settings().add(new StringSetting("text-3", "Line 3", ""));
    private final StringSetting line4 = settings().add(new StringSetting("text-4", "Line 4", ""));

    private boolean signScreenSeen;
    private boolean warned;

    public AutoSign() {
        super("autosign", "Auto Sign", "Writes the same text on every sign you open.", MeteorCategory.WORLD);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        signScreenSeen = false;
        warned = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null) {
            return;
        }
        boolean signOpen = self.openScreen().contains("sign");
        if (signOpen && !signScreenSeen) {
            signScreenSeen = true;
            if (!warned) {
                warned = true;
                info("Sign writing needs the sign-edit hook (docs/meteor/PATCHES.md, P-21); the sign waits for you.");
            }
        }
        if (!signOpen) {
            signScreenSeen = false;
        }
    }

    /** The four lines the update packet will carry once the hook lands. */
    public String[] lines() {
        return new String[] {line1.get(), line2.get(), line3.get(), line4.get()};
    }
}
