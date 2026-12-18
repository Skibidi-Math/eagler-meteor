package meteorport.features.nointeract;

import incari.framework.event.BlockBreak;
import incari.framework.event.Events;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * NoInteract: blocks interactions with certain types of inputs.
 *
 * <p>The part the port can do today is the block side: with the mining switch on, block-break
 * events are cancelled — for every block, or for the comma-separated block ids when a list is
 * given — so those blocks never start breaking.
 *
 * <p>Known gaps against Meteor 1:1 (docs/meteor/PATCHES.md, P-41 mining control): Meteor cancels
 * block and entity interaction through the game's own interact events, with hand filters, list
 * modes, and the friends, babies and nametagged rules. The facade has no interact event to cancel
 * (only the break event it fires), so the entity group and the block-interact group are guarded
 * no-ops until the hook lands.
 */
public final class NoInteract extends MeteorModule {

    /** Splits the block list; {@code ,} is no regex. */
    private static final java.util.regex.Pattern LIST_SPLIT = java.util.regex.Pattern.compile(",");

    private final BooleanSetting blockMine = settings()
            .bool("block-mine", "Cancel block mining", false)
            .describedAs("Cancels mining; with a list below, only those blocks.");
    private final StringSetting blockMineIds = settings()
            .add(new StringSetting("block-mine-ids", "Mined block ids", ""))
            .describedAs("Block ids mining is cancelled for, separated by commas; empty means every block.");

    public NoInteract() {
        super("nointeract", "No Interact", "Blocks interactions with certain types of inputs.", MeteorCategory.PLAYER);
        on(Events.BLOCK_BREAK, this::onBlockBreak);
    }

    @SuppressWarnings("StringSplitter")
    private void onBlockBreak(BlockBreak block) {
        if (!blockMine.get()) {
            return;
        }
        MeteorGame game = meteor();
        if (game == null) {
            return;
        }
        SelfView self = game.self();
        if (self == null || self.dead()) {
            return;
        }
        String list = blockMineIds.get();
        if (list.isBlank()) {
            block.cancel();
            return;
        }
        for (String id : LIST_SPLIT.split(list)) {
            if (block.blockName().equals(id.trim())) {
                block.cancel();
                return;
            }
        }
    }
}
