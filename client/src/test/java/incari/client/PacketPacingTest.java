package incari.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.PacketListener;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.PacketType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** {@link PacketPacing} handles packets in order, a frame's share at a time, and catches up. */
class PacketPacingTest {

    private static final long MS = 1_000_000L;

    private long now;
    private final List<Integer> handled = new ArrayList<>();
    private final Listener listener = new Listener();
    private final PacketProcessor processor = new PacketProcessor(Thread.currentThread());
    private int countQueued;

    @BeforeEach
    void enable() {
        PacketPacing.setEnabled(true);
        PacketPacing.clock = () -> now;
    }

    @AfterEach
    void disable() {
        PacketPacing.setEnabled(false);
        PacketPacing.clock = System::nanoTime;
    }

    @Test
    void cheapPacketsAreAllHandledInOneFrame() {
        queue(50, 0);
        assertThat(PacketPacing.handleShare(processor)).isFalse();
        assertThat(handled).hasSize(50);
        assertThat(PacketPacing.behind()).isZero();
    }

    @Test
    void aBurstIsSpreadOverFramesInOrder() {
        // Twelve chunks of 1.5 ms: a 4 ms share takes three a frame (the third starts at 3 ms).
        queue(12, 1_500_000L);
        assertThat(PacketPacing.handleShare(processor)).isTrue();
        assertThat(handled).containsExactly(0, 1, 2);
        assertThat(PacketPacing.behind()).isEqualTo(1);
        // The next frame has 6 ms: four more.
        assertThat(PacketPacing.handleShare(processor)).isTrue();
        assertThat(handled).hasSize(7);
        // Then 8 ms: the last five, and the frames are no longer behind.
        assertThat(PacketPacing.handleShare(processor)).isFalse();
        assertThat(handled).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11);
        assertThat(PacketPacing.behind()).isZero();
    }

    @Test
    void aFrameAlwaysHandlesOnePacket() {
        queue(3, 30 * MS);
        PacketPacing.handleShare(processor);
        assertThat(handled).containsExactly(0);
        PacketPacing.handleShare(processor);
        assertThat(handled).containsExactly(0, 1);
    }

    @Test
    void theShareStopsGrowingWhileBehind() {
        queue(400, 1 * MS);
        for (int frame = 0; frame < 20; frame++) {
            int before = handled.size();
            PacketPacing.handleShare(processor);
            assertThat(handled.size() - before).isLessThanOrEqualTo(16);
        }
    }

    /** Queues {@code count} packets that each take {@code nanos} on the clock. */
    private void queue(int count, long nanos) {
        for (int i = 0; i < count; i++) {
            int number = countQueued++;
            processor.scheduleIfPossible(listener, new TestPacket(() -> {
                handled.add(number);
                now += nanos;
            }));
        }
    }

    private record TestPacket(Runnable action) implements Packet<Listener> {
        @Override
        public PacketType<? extends Packet<Listener>> type() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void handle(Listener listener) {
            action.run();
        }
    }

    private static final class Listener implements PacketListener, PacketProcessor.Handler {
        @Override
        public PacketFlow flow() {
            return PacketFlow.CLIENTBOUND;
        }

        @Override
        public ConnectionProtocol protocol() {
            return ConnectionProtocol.PLAY;
        }

        @Override
        public void onDisconnect(DisconnectionDetails details) {}

        @Override
        public boolean isAcceptingMessages() {
            return true;
        }

        @Override
        public void onPacketError(Packet<?> packet, Exception cause) {
            throw new AssertionError(cause);
        }
    }
}
