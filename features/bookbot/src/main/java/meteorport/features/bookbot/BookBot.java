package meteorport.features.bookbot;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Book Bot: writes a book full of junk pages and signs it, DupersUnited's BookBot.
 *
 * <p>No screen is touched &mdash; the mod never opens one either: it sends the book packets
 * itself. While the module runs, every {@code delay} ticks it sends a progressive {@code
 * ServerboundEditBookPacket} (the pages so far, a draft), and when the last page is in it signs
 * with the title (Auto Sign) &mdash; the same packet with the title, plus the written content on
 * the client's own copy, the mod's preview &mdash; or tells you the pages are yours to sign.
 *
 * <p>The pages are the mod's junk: {@code Chars per Pages} random code points from its ASCII
 * pool (or its wider one with Special Chars), {@code Pages} of them. PaperMC Mode writes the
 * mod's fixed 100-page pattern instead &mdash; 49 pages of a three-byte lead and ASCII, the
 * break page, 50 pages of three-byte text &mdash; and hides the counts that don't apply. Hold a
 * writable book; anything else in hand stops the run ("Item changed, stopping bookbot!"), the
 * mod's own guard.
 */
public final class BookBot extends MeteorModule {

    private final Random random = new Random();

    private final StringSetting bookTitle = settings()
            .add(new StringSetting("title", "Title", "Silly"))
            .describedAs("The title the book signs with (the mod's is 16 letters at most).");
    private final IntSetting pageCount =
            settings().integer("pages", "Pages", 1, 100, 100).describedAs("How many pages the book holds.");
    private final IntSetting characterCount = settings()
            .integer("chars-per-page", "Chars per Pages", 1, 1024, 1024)
            .describedAs("How many random characters each page holds.");
    private final IntSetting delayTicks =
            settings().integer("delay", "Delay", 1, 20, 5).describedAs("Ticks between the book's writes.");
    private final BooleanSetting autoSign =
            settings().bool("auto-sign", "Auto Sign", true).describedAs("Signs the book when its pages are in.");
    private final BooleanSetting useSpecialChar = settings()
            .bool("special-chars", "Special Chars", false)
            .describedAs("Fills the pages from the mod's wider pool (0x80 to 0xD800).");
    private final BooleanSetting papermc = settings()
            .bool("papermc", "PaperMC Mode", false)
            .describedAs("Writes the mod's fixed 100-page pattern instead of the random pages.");

    /** The junk pages this run writes, made when it starts. */
    private final List<String> cachedPages = new ArrayList<>();

    private int currentPage;
    private int tickCounter;

    public BookBot() {
        super("bookbot", "Book Bot", "Automatically writes in books.", MeteorCategory.PACKET);
        // The mod hides the counts PaperMC Mode ignores.
        pageCount.visibleWhen(() -> !papermc.get());
        characterCount.visibleWhen(() -> !papermc.get());
        useSpecialChar.visibleWhen(() -> !papermc.get());
        tickEveryTick();
    }

    /** The run starts when the module turns on: the pages are made, the book checked. */
    @Override
    protected void onEnable() {
        cachedPages.clear();
        if (papermc.get()) {
            // The mod's fixed pattern: 49 pages of a three-byte lead and ASCII, the break page,
            // then 50 pages of three-byte text.
            for (int i = 0; i < 49; i++) {
                cachedPages.add(junk(0x800, 0xD800, 1) + junk(0x21, 0x80, 1023));
            }
            cachedPages.add(junk(0x800, 0xD800, 110) + junk(0x80, 0x800, 1) + junk(0x21, 0x80, 913));
            for (int i = 0; i < 50; i++) {
                cachedPages.add(junk(0x800, 0xD800, 1024));
            }
        } else {
            int poolLow = useSpecialChar.get() ? 0x80 : 0x21;
            int poolHigh = useSpecialChar.get() ? 0xD800 : 0x80;
            for (int i = 0; i < pageCount.get(); i++) {
                cachedPages.add(junk(poolLow, poolHigh, characterCount.get()));
            }
        }
        currentPage = 0;
        tickCounter = 0;
    }

    @Override
    protected void onDisable() {
        cachedPages.clear();
        currentPage = 0;
        tickCounter = 0;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        SelfView self = game == null ? null : game.self();
        if (self == null) {
            // Left the world: the run is over, quietly.
            setEnabled(false);
            return;
        }
        String held = self.heldItemId();
        if (!held.endsWith("writable_book")) {
            // The mod's two guards: nothing written yet is its start guard's line, anything
            // written is the item having changed under the run.
            if (currentPage == 0 && tickCounter == 0) {
                info("Hold a Writable Book!");
            } else {
                info("Item changed, stopping bookbot!");
            }
            setEnabled(false);
            return;
        }
        if (tickCounter < delayTicks.get()) {
            tickCounter++;
            return;
        }
        tickCounter = 0;
        int slot = self.selectedSlot();
        if (currentPage < cachedPages.size()) {
            currentPage++;
            // The mod's progressive write: the book holds the pages so far, still a draft.
            game.sendEditBook(slot, cachedPages.subList(0, currentPage), null);
            return;
        }
        if (autoSign.get()) {
            String title = bookTitle.get();
            game.sendEditBook(slot, cachedPages, title);
            info("Finished writing the " + title + " book.");
        } else {
            info("Pages filled, you can sign manually.");
        }
        setEnabled(false);
    }

    /** The mod's append: {@code length} random code points from [{@code low}, {@code high}). */
    private String junk(int low, int high, int length) {
        StringBuilder page = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            page.appendCodePoint(low + random.nextInt(high - low));
        }
        return page.toString();
    }

    /** The pages this run made, for the module list. */
    public List<String> pages() {
        return List.copyOf(cachedPages);
    }
}
