package incari.client.memory;

import incari.client.platform.ClientPlatform;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.ticks.LevelChunkTicks;
import org.jspecify.annotations.Nullable;

/**
 * The sections of chunks the client unloaded, given to the chunks it loads next (ADR 0086). A
 * chunk's blocks live as long as the chunk stays in view, long enough for the browser's collector
 * to move them to its old generation, and when the chunk goes they're garbage there: at render
 * distance 8 a fly-through loads and unloads about 12 chunks a second, most of what fills the old
 * generation and sets off its collections. A section reads a chunk packet into the arrays it
 * already has wherever the new blocks need as many bits each as the old ones did (the game's own
 * {@code PalettedContainer.read}, which a chunk sent again already goes through), so a new chunk
 * made with an old chunk's sections mostly keeps its arrays.
 *
 * <p>A chunk's sections are taken two frames after it unloads: nothing the game does within a frame
 * (the light engine's cache of the last chunks it read, a queued light check) still reads them by
 * then, and the mesher reads its own copies. The unloaded chunk's sections become one shared
 * all-air section, so anything still holding the chunk reads air from it, never another chunk's
 * blocks. Only where the game's threads all run on one thread: elsewhere another thread may be
 * reading the chunk. {@code ?sections=game} makes every chunk's sections new, as the game does.
 *
 * <p>One per client chunk cache, so what it keeps goes with the level. Game thread.
 */
public final class ChunkReuse {

    /** Frames between a chunk unloading and its sections going to another chunk. */
    static final int FRAMES_BEFORE_REUSE = 2;

    /** The most unloaded chunks' sections kept at once (more go to the collector). */
    static final int MOST_KEPT = 64;

    private static volatile boolean enabled = true;

    private final ArrayDeque<LevelChunk> unloaded = new ArrayDeque<>();
    private final IntArrayFIFOQueue unloadedFrames = new IntArrayFIFOQueue();
    private final ArrayList<LevelChunkSection[]> spare = new ArrayList<>();
    private @Nullable LevelChunkSection air;
    private int frame;
    private long reused;
    private long made;

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    private static boolean active() {
        return enabled && ClientPlatform.oneThread();
    }

    /** Hook ({@code ClientLevel.unload}): {@code chunk} left the client's chunk cache. */
    public void unloaded(LevelChunk chunk) {
        if (!active() || chunk instanceof EmptyLevelChunk || unloaded.size() >= MOST_KEPT) {
            return;
        }
        unloaded.addLast(chunk);
        unloadedFrames.enqueue(frame);
    }

    /**
     * Hook ({@code ClientLevel.update}, once a frame before the light engine runs): takes the
     * sections of chunks unloaded long enough ago, and lets light arrays freed since go back to use
     * ({@link LightArrays#frame}).
     */
    public void frame(ClientLevel level) {
        frame++;
        LightArrays.frame();
        while (!unloaded.isEmpty() && frame - unloadedFrames.firstInt() >= FRAMES_BEFORE_REUSE) {
            LevelChunk chunk = unloaded.removeFirst();
            unloadedFrames.dequeueInt();
            // A chunk the cache still holds (none should be) keeps its sections.
            if (stillLoaded(level, chunk) || spare.size() >= MOST_KEPT) {
                continue;
            }
            LevelChunkSection[] sections = chunk.getSections();
            spare.add(sections.clone());
            Arrays.fill(sections, air(level));
        }
    }

    /**
     * Hook ({@code ClientChunkCache.replaceWithPacketData}): a new chunk for a packet to fill,
     * made with an unloaded chunk's sections where there are any.
     */
    public LevelChunk newChunk(ClientLevel level, ChunkPos pos) {
        if (spare.isEmpty() || !active()) {
            made++;
            return new LevelChunk(level, pos);
        }
        reused++;
        LevelChunkSection[] sections = spare.remove(spare.size() - 1);
        // As LevelChunk(level, pos) makes it, but with these sections; any of the wrong count are
        // left out and made new (ChunkAccess warns).
        return new LevelChunk(
                level,
                pos,
                UpgradeData.EMPTY,
                new LevelChunkTicks<>(),
                new LevelChunkTicks<>(),
                0L,
                sections,
                null,
                null);
    }

    @SuppressWarnings("ReferenceEquality") // the very chunk, not an equal one
    private static boolean stillLoaded(ClientLevel level, LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        return level.getChunkSource().getChunk(pos.x(), pos.z(), false) == chunk;
    }

    private LevelChunkSection air(ClientLevel level) {
        LevelChunkSection section = air;
        if (section == null) {
            section = new LevelChunkSection(level.palettedContainerFactory());
            air = section;
        }
        return section;
    }

    /** Chunks made with unloaded chunks' sections, and made new, since the level's start. */
    public String stats() {
        return reused + " reused, " + made + " new, " + spare.size() + " spare";
    }

    long reusedCount() {
        return reused;
    }

    int spareCount() {
        return spare.size();
    }
}
