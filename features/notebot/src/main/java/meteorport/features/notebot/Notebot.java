package meteorport.features.notebot;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.IntSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;
import meteorport.game.WorldView;

/**
 * Notebot: plays songs through note blocks below you.
 *
 * <p>Meteor reads the note blocks in range (their pitch and instrument from the block
 * entities), loads a song file, and presses the right blocks at the right ticks by sending
 * the interact packets. The port can see block ids but not a note block's pitch or instrument
 * (block-entity fields beyond the type name are opaque), so it can't map a song onto the
 * blocks; pressing them blind would play noise.
 *
 * <p>What needs the hook (docs/meteor/PATCHES.md, P-27's block-entity data, plus the note
 * read; Meteor's {@code NoteBlockEntity} access): pitch and instrument per note block. The
 * polyphony and press-delay settings below describe what the player will drive then. The
 * module reports the note blocks it can see today.
 */
public final class Notebot extends MeteorModule {

    private final BooleanSetting poly = settings()
            .bool("poly", "Polyphonic", false)
            .describedAs("Presses several blocks per tick when the song needs it; needs the note read (P-27).");
    private final IntSetting pressDelay = settings()
            .integer("press-delay", "Press delay (ticks)", 0, 20, 2)
            .describedAs("Ticks between pressing the same block again.");
    private final IntSetting range =
            settings().integer("range", "Range", 1, 6, 4).describedAs("How far away note blocks count.");

    private boolean warnedEmpty;

    public Notebot() {
        super("notebot", "Notebot", "Plays songs through note blocks.", MeteorCategory.MISC);
        tickEveryTick();
    }

    @Override
    protected void onEnable() {
        warnedEmpty = false;
    }

    @Override
    protected void onTick() {
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        WorldView world = game.worldView();
        if (self == null || self.dead() || world == null) {
            return;
        }

        int px = (int) Math.floor(self.x());
        int py = (int) Math.floor(self.y());
        int pz = (int) Math.floor(self.z());
        int found = 0;
        for (int dy = -range.get(); dy <= range.get(); dy++) {
            for (int dx = -range.get(); dx <= range.get(); dx++) {
                for (int dz = -range.get(); dz <= range.get(); dz++) {
                    if (world.block(px + dx, py + dy, pz + dz).id().equals("minecraft:note_block")) {
                        found++;
                    }
                }
            }
        }
        if (found > 0 && !warnedEmpty) {
            warnedEmpty = true;
            info("Found " + found
                    + " note blocks in range; their pitches need the note read (P-27), so nothing plays yet. "
                    + "Profile: " + (poly.get() ? "polyphonic, " : "monophonic, ") + "press delay " + pressDelay.get()
                    + ".");
        }
    }
}
