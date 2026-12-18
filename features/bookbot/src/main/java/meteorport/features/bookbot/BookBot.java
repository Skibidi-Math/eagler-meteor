package meteorport.features.bookbot;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Book Bot: writes pages into a book and signs it for you.
 *
 * <p>Meteor takes the book's edit screen and drives it: it fills the pages from its file,
 * optional line shuffle, and signs or books-and-quills through the screen's buttons and
 * container clicks. The port can see which screen is open but can't write into it: the book
 * screen's text areas and buttons are out of the facade's reach.
 *
 * <p>What needs the hook: container and screen access (docs/meteor/PATCHES.md, P-27; Meteor's
 * {@code BookEditScreen} access and its container moves). The settings below describe what the
 * hook will drive: the page text (one StringSetting, pages separated by a {@code |}), the
 * per-page delay, and whether to sign when done.
 */
public final class BookBot extends MeteorModule {

    private final StringSetting text = settings()
            .add(new StringSetting("text", "Text", ""))
            .describedAs("Pages separated by '|'; edited through the profile config until text settings render.");
    private final IntSetting delay =
            settings().integer("delay", "Delay (ticks)", 1, 100, 10).describedAs("Ticks between page turns.");
    private final BooleanSetting sign =
            settings().bool("sign", "Sign", false).describedAs("Signs the book once the pages are written.");

    private boolean bookScreenSeen;

    public BookBot() {
        super("bookbot", "Book Bot", "Writes pages into a book and signs it.", MeteorCategory.MISC);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        bookScreenSeen = false;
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
        String screen = self.openScreen();
        boolean bookOpen = screen.contains("book");
        if (bookOpen && !bookScreenSeen) {
            bookScreenSeen = true;
            info("Book screen control isn't ported yet (docs/meteor/PATCHES.md, P-27); write by hand for now. "
                    + "Profile: " + pages().length + " page(s), delay " + delay.get()
                    + " ticks, " + (sign.get() ? "sign when done." : "no signature."));
        }
        if (!bookOpen) {
            bookScreenSeen = false;
        }
    }

    /** The pages the hook will write once P-27 lands: the text split on '|'. */
    public String[] pages() {
        String value = text.get();
        if (value.isEmpty()) {
            return new String[0];
        }
        return value.split("\\|", -1);
    }
}
