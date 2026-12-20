package incari.classlib.substitutes.com.viaversion.viaversion.api.type.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.viaversion.viaversion.api.type.types.LongArrayType;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.nio.ByteOrder;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** The browser's {@code LongArrayType} reads and writes the same bytes as Via's own (run on the JVM). */
class TLongArrayTypeTest {

    @Test
    void writesWhatViasOwnWrites() {
        // Under and over Via's bulk-write threshold; heap and direct buffers, as Via's fast path
        // depends on them; and a little-endian view, which Via writes the slow way.
        for (int count : new int[] {0, 1, 31, 32, 33, 256}) {
            long[] values = values(count);
            for (Supplier<ByteBuf> buffers : buffers()) {
                ByteBuf ours = buffers.get();
                ByteBuf vias = buffers.get();
                new TLongArrayType().write(ours, values);
                new LongArrayType().write(vias, values);
                assertThat(ByteBufUtil.getBytes(ours)).isEqualTo(ByteBufUtil.getBytes(vias));

                ours = buffers.get();
                vias = buffers.get();
                TLongArrayType.writeFixedLength(ours, values);
                LongArrayType.writeFixedLength(vias, values);
                assertThat(ByteBufUtil.getBytes(ours)).isEqualTo(ByteBufUtil.getBytes(vias));
            }
        }
    }

    @Test
    void readsWhatViasOwnWrites() {
        long[] values = values(100);
        ByteBuf prefixed = Unpooled.buffer();
        new LongArrayType().write(prefixed, values);
        assertThat(new TLongArrayType().read(prefixed)).isEqualTo(values);
        assertThat(prefixed.isReadable()).isFalse();

        ByteBuf fixed = Unpooled.buffer();
        new LongArrayType(100).write(fixed, values);
        assertThat(new TLongArrayType(100).read(fixed)).isEqualTo(values);
        fixed.readerIndex(0);
        assertThat(TLongArrayType.readFixedLength(fixed, 100)).isEqualTo(values);
    }

    @Test
    void refusesBadLengthsAsViaDoes() {
        assertThatThrownBy(() -> new TLongArrayType(3).write(Unpooled.buffer(), values(2)))
                .isInstanceOf(IllegalArgumentException.class);
        // A prefix of 5 longs with only 2 behind it.
        ByteBuf truncated = Unpooled.buffer().writeByte(5).writeLong(1).writeLong(2);
        assertThatThrownBy(() -> new TLongArrayType().read(truncated)).isInstanceOf(IllegalArgumentException.class);
        // A negative prefix (VarInt -1).
        ByteBuf negative = Unpooled.buffer().writeBytes(new byte[] {-1, -1, -1, -1, 15});
        assertThatThrownBy(() -> new TLongArrayType().read(negative)).isInstanceOf(IllegalArgumentException.class);
    }

    @SuppressWarnings("deprecation") // order(): Via still checks it, so it's still a case
    private static List<Supplier<ByteBuf>> buffers() {
        return List.of(
                () -> Unpooled.buffer(4),
                () -> Unpooled.directBuffer(4),
                () -> Unpooled.buffer(4).order(ByteOrder.LITTLE_ENDIAN));
    }

    private static long[] values(int count) {
        long[] values = new long[count];
        for (int i = 0; i < count; i++) {
            values[i] = 0x0123_4567_89AB_CDEFL * (i + 1) ^ -i;
        }
        return values;
    }
}
