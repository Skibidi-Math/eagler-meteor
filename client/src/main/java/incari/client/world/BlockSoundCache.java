package incari.client.world;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.jspecify.annotations.Nullable;

/**
 * A block state's sound set, kept on the state. 26.4 made sound sets a data registry, so every
 * step, fall, hit and place sound looks its set up by key: the registry in the level's registry
 * access, then the key in it (two hash lookups and two {@code Optional}s), on the page and in the
 * server worker alike.
 *
 * <p>A cached set is good for one registry access: a frozen registry's values never change, and
 * new registries (another world, another server, reconfiguration) come in a new access. Each access
 * gets a number when first seen, and a state's entry holds the number it was looked up under. The
 * client and the server each keep their own entry on the state, since on the desktop the integrated
 * server's levels and the client's level step on the same states with different accesses. Entries
 * hold the number, not the access, so a state stepped on once doesn't keep a left world's
 * registries alive; only the newest access of each side is held here.
 */
public final class BlockSoundCache {

    /** The access a side's levels use now and its number. Immutable: read without a lock. */
    private record Access(RegistryAccess registries, int number) {}

    /** A state's sound set and the access number it was looked up under. Immutable. */
    private record Entry(int number, BlockSoundSet sounds) {}

    private static final AtomicInteger NUMBERS = new AtomicInteger();
    private static volatile @Nullable Access client;
    private static volatile @Nullable Access server;

    private BlockSoundCache() {}

    /**
     * Hook ({@code BlockStateBase.getSounds(LevelReader)}): the state's sound set in the level's
     * registries, or {@link BlockSoundSet#EMPTY}, as the game answers. Hot path, any thread.
     */
    public static BlockSoundSet get(BlockBehaviour.BlockStateBase state, LevelReader level) {
        boolean clientSide = level.isClientSide();
        int number = number(clientSide, level.registryAccess());
        Object cached = clientSide ? state.incariClientSounds : state.incariServerSounds;
        if (cached instanceof Entry entry && entry.number == number) {
            return entry.sounds;
        }
        Entry entry = new Entry(number, lookUp(state, level.registryAccess()));
        if (clientSide) {
            state.incariClientSounds = entry;
        } else {
            state.incariServerSounds = entry;
        }
        return entry.sounds;
    }

    /** The number of a side's access, giving a new one when the side's access has changed. */
    private static int number(boolean clientSide, RegistryAccess registries) {
        Access current = clientSide ? client : server;
        if (current != null && current.registries == registries) {
            return current.number;
        }
        Access next = new Access(registries, NUMBERS.incrementAndGet());
        if (clientSide) {
            client = next;
        } else {
            server = next;
        }
        return next.number;
    }

    /** The uncached lookup. */
    static BlockSoundSet lookUp(BlockBehaviour.BlockStateBase state, RegistryAccess registries) {
        Optional<ResourceKey<BlockSoundSet>> key = state.getSounds();
        if (key.isEmpty()) {
            return BlockSoundSet.EMPTY;
        }
        return registries.get(key.get()).<BlockSoundSet>map(Holder::value).orElse(BlockSoundSet.EMPTY);
    }
}
