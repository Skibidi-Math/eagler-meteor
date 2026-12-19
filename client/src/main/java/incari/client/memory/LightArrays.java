package incari.client.memory;

import incari.client.platform.ClientPlatform;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.chunk.DataLayer;

/**
 * Light arrays used again (ADR 0086). Each loaded section's sky and block light is a 2,048-byte
 * array that lives as long as the chunk is in view, long enough for the browser's collector to move
 * it to its old generation, and is garbage there when the chunk goes (or when the light engine
 * replaces it with an updated copy): about a third of what a fly-through leaves in the old
 * generation. Here the client's light engine hands back each array it stops using, and the arrays
 * light packets decode into, and the copies the light engine makes, are taken from those.
 *
 * <p>An array goes back once neither of the light engine's maps holds its layer (ADR 0032 keeps
 * the visible map up to date in place, so a layer leaves it at a known moment) and no queued data
 * waits to bring it back. Something may still be reading the layer then: a mesher snapshot reads
 * light arrays for a section and can pause between frames part-way (ADR 0027). So an array given
 * back in one frame is used again only from a later frame, and not while any snapshot that began
 * by that frame is still reading ({@link #readStarted}). Only the client's own light, and only
 * where the game's threads all run on one thread. {@code ?lightarrays=game} makes every array new.
 *
 * <p>Game thread (the codec runs on the network's thread, the same thread in the page).
 */
public final class LightArrays {

    /** A light layer's bytes. */
    static final int SIZE = DataLayer.SIZE;

    /** The most arrays kept ready (1 MB), and waiting for readers to finish. */
    static final int MOST_KEPT = 512;

    private static volatile boolean enabled = true;
    private static final Pool POOL = new Pool();

    private LightArrays() {}

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    private static boolean active() {
        return enabled && ClientPlatform.oneThread();
    }

    /** The game's codec for a light packet's arrays, decoding into kept arrays. */
    public static StreamCodec<ByteBuf, byte[]> codec(StreamCodec<ByteBuf, byte[]> game) {
        return new StreamCodec<>() {
            @Override
            public byte[] decode(ByteBuf buffer) {
                if (!active()) {
                    return game.decode(buffer);
                }
                int start = buffer.readerIndex();
                // The game's checks and errors for any other length, or a short packet.
                if (VarInt.read(buffer) != SIZE || buffer.readableBytes() < SIZE) {
                    buffer.readerIndex(start);
                    return game.decode(buffer);
                }
                byte[] array = POOL.take();
                buffer.readBytes(array);
                return array;
            }

            @Override
            public void encode(ByteBuf buffer, byte[] value) {
                game.encode(buffer, value);
            }
        };
    }

    /** Hook ({@code DataLayer.copy}): a copy of a layer's array, in a kept array where there is one. */
    public static byte[] copyOf(byte[] data) {
        if (!active() || data.length != SIZE) {
            return data.clone();
        }
        byte[] array = POOL.take();
        System.arraycopy(data, 0, array, 0, SIZE);
        return array;
    }

    /** {@code layer} is no longer the client's: its array may be used again once nothing reads it. */
    static void released(DataLayer layer) {
        if (active() && !layer.isDefinitelyHomogenous()) {
            POOL.release(layer.getData());
        }
    }

    /** Once a frame ({@link ChunkReuse#frame}): arrays nothing reads any more go back to use. */
    static void frame() {
        POOL.frame();
    }

    /**
     * A reader of light arrays that may pause between frames starts; pass what this returns to
     * {@link #readFinished}.
     */
    public static long readStarted() {
        return active() ? POOL.readStarted() : -1;
    }

    public static void readFinished(long started) {
        if (started >= 0) {
            POOL.readFinished(started);
        }
    }

    /** Arrays taken from those kept, and made new. */
    public static String stats() {
        return POOL.reused + " reused, " + POOL.made + " new";
    }

    /** The arrays, those waiting for readers, and the frames readers started in. */
    static final class Pool {

        private final ArrayList<byte[]> ready = new ArrayList<>();
        private final ArrayList<byte[]> waiting = new ArrayList<>();
        private final LongArrayList waitingSince = new LongArrayList();
        private final LongArrayList readers = new LongArrayList();
        private long frame;
        long reused;
        long made;

        byte[] take() {
            if (ready.isEmpty()) {
                made++;
                return new byte[SIZE];
            }
            reused++;
            return ready.remove(ready.size() - 1);
        }

        void release(byte[] array) {
            if (array.length == SIZE && waiting.size() < MOST_KEPT) {
                waiting.add(array);
                waitingSince.add(frame);
            }
        }

        void frame() {
            frame++;
            long oldestReader = frame;
            for (int i = 0; i < readers.size(); i++) {
                oldestReader = Math.min(oldestReader, readers.getLong(i));
            }
            // Given back before the oldest reader began, and before this frame.
            int free = 0;
            while (free < waiting.size() && waitingSince.getLong(free) < oldestReader) {
                free++;
            }
            for (int i = 0; i < free && ready.size() < MOST_KEPT; i++) {
                ready.add(waiting.get(i));
            }
            waiting.subList(0, free).clear();
            waitingSince.removeElements(0, free);
        }

        long readStarted() {
            readers.add(frame);
            return frame;
        }

        void readFinished(long started) {
            int index = readers.indexOf(started);
            if (index >= 0) {
                readers.removeLong(index);
            }
        }

        int readyCount() {
            return ready.size();
        }

        int waitingCount() {
            return waiting.size();
        }
    }
}
