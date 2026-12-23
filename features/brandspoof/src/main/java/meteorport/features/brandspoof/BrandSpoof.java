package meteorport.features.brandspoof;

import meteorport.MeteorCategory;
import meteorport.MeteorModule;

/**
 * Brand Spoof: spoofs your client brand as vanilla, DupersUnited's BrandSpoof.
 *
 * <p>The mod rewrites the client's outgoing brand (its {@code ClientBrandRetriever} mixin answers
 * "vanilla"). The brand moves at the handshake, below the port's events (PATCHES P-24 &mdash; the
 * same hook the port's Server Spoof waits on, whose Spoof-brand setting does this module's work),
 * so the module is an honest stub: the setting ships, nothing runs, nothing throws, and P-24
 * honors both modules when it lands.
 */

public final class BrandSpoof extends MeteorModule {

    public BrandSpoof() {
        super("brandspoof", "Brand Spoof", "Spoofs your client brand as vanilla.", MeteorCategory.MISC);
        // No listeners: the behavior sits below the port's events; its hook's doc says what
        // reads these settings when it lands.
    }
}
