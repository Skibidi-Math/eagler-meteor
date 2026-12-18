package meteorport.features.serverspoof;

import incari.framework.setting.BooleanSetting;
import incari.framework.setting.StringSetting;
import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Server Spoof: pretends to be a vanilla client.
 *
 * <p>Meteor rewrites the client's outgoing brand payload ({@code ServerboundCustomPayloadPacket}
 * carrying {@code BrandPayload}) to the chosen string, answers server resource pack pushes with
 * acceptance without loading anything, and optionally blocks outgoing plugin channels that
 * contain a keyword ({@code fabric}, {@code minecraft:register}).
 *
 * <p>All three live in the connection layer below the port's events: the brand is written at
 * handshake, the resource-pack response is the game's own screen flow, and the channels are
 * custom payloads the {@code PacketEvent} can't name or edit. The spoofing hook (docs/meteor/
 * PATCHES.md, P-24; Meteor's {@code ClientConnectionMixin} for the brand,
 * {@code ClientPlayNetworkHandlerMixin} for resource packs and the channel filter) carries this
 * module's settings the day it lands. Meanwhile the module is an honest stub: settings ship,
 * nothing runs, nothing throws.
 */
public final class ServerSpoof extends MeteorModule {

    private final BooleanSetting spoofBrand = settings()
            .bool("spoof-brand", "Spoof brand", true)
            .describedAs("Reports the brand below to the server; needs the connection hook (P-24).");
    private final StringSetting brand = settings()
            .add(new StringSetting("brand", "Brand", "vanilla"))
            .describedAs("The brand the server sees; edit through the profile config until text settings render.")
            .visibleWhen(spoofBrand::get);
    private final BooleanSetting resourcePack = settings()
            .bool("resource-pack", "Spoof resource pack", false)
            .describedAs("Answers server resource pack pushes with acceptance; needs P-24.");
    private final BooleanSetting blockChannels = settings()
            .bool("block-channels", "Block channels", true)
            .describedAs("Drops outgoing plugin channels containing a keyword; needs P-24.");
    private final StringSetting channels = settings()
            .add(new StringSetting("channels", "Channels", "fabric,minecraft:register"))
            .describedAs("Comma-separated channel name keywords to block.")
            .visibleWhen(blockChannels::get);

    public ServerSpoof() {
        super("serverspoof", "Server Spoof", "Pretends to be a vanilla client.", MeteorCategory.MISC);
        // No listeners: the brand and channels move under the handshake, below PacketEvent.
        // P-24's adapter reads these settings directly.
    }

    /** The brand the hook should write once it lands. */
    public String brandToReport() {
        return spoofBrand.get() ? brand.get() : "";
    }

    /** Whether the hook should answer server resource-pack pushes with acceptance. */
    public boolean acceptResourcePacks() {
        return resourcePack.get();
    }

    /** The channel-name keywords the hook should drop outgoing payloads for, comma separated. */
    public String blockedChannelKeywords() {
        return channels.get();
    }
}
