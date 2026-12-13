package meteorport.features.speedmine;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import incari.framework.setting.IntSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * SpeedMine: allows you to quickly mine blocks.
 *
 * <p>Meteor's Damage mode tops the client's break progress up once it passes 0.7, so the block
 * finishes the moment the server's timing allows; Normal mode raises the mining speed multiplier;
 * Haste mode applies a hidden haste effect; the Grim bypass adds an abort packet above the block
 * to slip past Grim's fastbreak check. All four write into the client's mining internals, which
 * the facade can't reach yet (docs/meteor/PATCHES.md, P-41 mining control, P-43 status effect
 * access for Haste, P-42 packet fields for the Grim bypass), so the module ships the
 * settings and stands by.
 *
 * <p>The block list and filter Meteor mines fast for are one string of block ids here, in the same
 * comma-separated shape as the other text settings, until text lists render.
 */
public final class SpeedMine extends MeteorModule {

    /** Splits the block list; {@code ,} is no regex. */
    private static final java.util.regex.Pattern LIST_SPLIT = java.util.regex.Pattern.compile(",");

    private enum Mode {
        Normal,
        Haste,
        Damage
    }

    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Damage, value -> switch (value) {
                case Normal -> "Normal";
                case Haste -> "Haste";
                case Damage -> "Damage";
            });
    private final StringSetting blocks = settings()
            .add(new StringSetting("blocks", "Blocks", ""))
            .describedAs("Block ids the module works for, separated by commas; empty means every block.");
    private final FloatSetting modifier = settings()
            .decimal("modifier", "Modifier", 0, 10, 0.1f, 1.4f)
            .describedAs("Mining speed multiplier; 0.2 more is one haste level.");
    private final IntSetting hasteAmplifier = settings()
            .integer("haste-amplifier", "Haste amplifier", 1, 5, 2)
            .describedAs("What level of haste to apply in Haste mode.");
    private final BooleanSetting instamine = settings()
            .bool("instamine", "Instamine", true)
            .describedAs("Instantly mines blocks under certain conditions.");
    private final BooleanSetting grimBypass = settings()
            .bool("grim-bypass", "Grim bypass", false)
            .describedAs("Sends the abort packet Grim's fastbreak check looks for (needs P-42).");

    public SpeedMine() {
        super("speedmine", "Speed Mine", "Allows you to quickly mine blocks.", MeteorCategory.PLAYER);
        tickEveryTick();
    }

    @Override
    protected void onTick() {
        // Mining progress, haste and the Grim bypass all sit behind the facade's hooks
        // (P-41, P-43, P-42). Nothing to do until they land; the settings keep their values.
    }

    /** Whether the block id is one the module should work on. */
    @SuppressWarnings("StringSplitter")
    public boolean filter(String blockName) {
        String list = blocks.get();
        if (list.isBlank()) {
            return true;
        }
        for (String id : LIST_SPLIT.split(list)) {
            if (blockName.equals(id.trim())) {
                return true;
            }
        }
        return false;
    }

    /** Whether instant breaking should apply, as Meteor's other modules ask it. */
    public boolean instamine() {
        return isEnabled() && mode.get() == Mode.Damage && instamine.get();
    }

    /** The mining speed multiplier the adapter applies once the mining hook (P-41) lands; 1 while off. */
    public float modifier() {
        return isEnabled() ? modifier.get() : 1;
    }

    /** The hidden haste level for Haste mode once status effects (P-43) land; 0 while off. */
    public int hasteAmplifier() {
        return isEnabled() && mode.get() == Mode.Haste ? hasteAmplifier.get() : 0;
    }

    /** Whether the Grim abort packet should be sent above the block; needs packet fields (P-42). */
    public boolean grimBypass() {
        return isEnabled() && grimBypass.get();
    }
}
