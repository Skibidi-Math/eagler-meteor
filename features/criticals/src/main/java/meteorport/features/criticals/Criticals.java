package meteorport.features.criticals;

import incari.framework.event.ClickListener;
import incari.framework.event.Events;
import incari.framework.event.PlayerMove;
import incari.framework.setting.BooleanSetting;
import incari.framework.setting.ChoiceSetting;
import incari.framework.setting.FloatSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorGame;
import meteorport.MeteorModule;
import meteorport.game.SelfView;

/**
 * Criticals: makes your hits land as criticals, Meteor's way.
 *
 * <p>Meteor's Jump mode cancels the hit, jumps and re-attacks at the apex, so every hit lands
 * while falling. The port can't cancel a swing through the facade: instead it hops the moment
 * the attack is pressed (and again on the aura's attack), so the hit that lands a few ticks later
 * comes down while falling — the first swing of a fresh combo still hits flat. The Mace group
 * raises the hop so a mace smash gains fall distance, as Meteor's extra-height setting does.
 *
 * <p>Known gaps against Meteor 1:1: Packet mode sends a move packet with a faked on-ground status
 * right before the hit; the port's facade can't construct that packet yet (docs/meteor/PATCHES.md,
 * P-09). Cancelling the first swing needs the pre-attack hook (P-08); until then Packet mode falls
 * back to the Jump behaviour and the very first hit of a combo stays flat.
 */
public final class Criticals extends MeteorModule {

    private enum Mode {
        /** Hop before the hit, the visible way. */
        Jump,
        /** Fake the on-ground status in the move packets (needs hook P-09; hops meanwhile). */
        Packet
    }

    @SuppressWarnings("UnusedVariable")
    // Documented gap (javadoc): the setting stays for Meteor-compatible profiles.
    private final ChoiceSetting<Mode> mode = settings()
            .choice("mode", "Mode", Mode.values(), Mode.Jump, value -> switch (value) {
                case Jump -> "Jump";
                case Packet -> "Packet";
            });

    private final BooleanSetting ka = settings()
            .bool("ka", "Only with aura", false)
            .describedAs("Only hops while Kill Aura or Trigger Bot is active.");
    private final BooleanSetting mace =
            settings().bool("mace", "Mace", true).describedAs("Raises the hop for the mace's fall-distance bonus.");
    private final FloatSetting extraHeight = settings()
            .decimal("extra-height", "Extra height", 0, 3, 0.1f, 0)
            .describedAs("How much higher the mace hop goes.");

    private boolean attackingRecently;
    private int cooldown;

    public Criticals() {
        super("criticals", "Criticals", "Makes your hits land as criticals.", MeteorCategory.COMBAT);
        tickEveryTick();
        // Hop as the swing starts, so the follow-up hit lands while falling (Meteor's Jump mode).
        on(Events.CLICK, (ClickListener) button -> {
            if (button == ClickListener.LEFT) {
                hopIfAble();
            }
        });
        on(Events.ATTACK, reach -> attackingRecently = true);
    }

    @Override
    protected void onEnable() {
        attackingRecently = false;
        cooldown = 0;
    }

    @Override
    protected void onTick() {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (ka.get() && attackingRecently) {
            MeteorGame game = meteor();
            if (game != null && game.self() != null && !game.self().dead()) {
                hopIfAble();
            }
            attackingRecently = false;
        }
    }

    private void hopIfAble() {
        if (cooldown > 0) {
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
        boolean canCrit = self.onGround() && !self.touchingWater() && !self.touchingLava() && !self.climbing();
        if (canCrit) {
            float height = 0.1f;
            if (mace.get()) {
                height += extraHeight.get();
            }
            self.addVel(0, height, 0);
            cooldown = 4;
        }
    }

    /** The movement listener is unused today; the hop drives the critical. */
    void onMove(PlayerMove move) {
        // Packet-mode criticals will cancel the step's ground flag here once hook P-09 lands.
    }
}
