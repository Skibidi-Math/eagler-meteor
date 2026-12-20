package incari.classlib.substitutes.java.util;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * {@code java.util.Base64}, in place of TeaVM's, which has only the basic and URL coders. The game
 * reads Mojang's chat-signing keys as PEM text through the MIME decoder (line breaks and the PEM
 * frame's dashes are skipped), and TeaVM's basic decoder refused them, so no signed-in player had
 * a chat key in the browser (issue #47). Written from the JDK's documented behaviour (RFC 4648 and
 * RFC 2045).
 */
public final class TBase64 {

    private static final byte[] BASIC_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
            .getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    private static final byte[] URL_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
            .getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    private static final int[] BASIC_VALUES = values(BASIC_ALPHABET);
    private static final int[] URL_VALUES = values(URL_ALPHABET);
    private static final byte[] CRLF = {'\r', '\n'};
    private static final int MIME_LINE = 76;

    private static final Encoder ENCODER = new Encoder(BASIC_ALPHABET, null, -1, true);
    private static final Encoder URL_ENCODER = new Encoder(URL_ALPHABET, null, -1, true);
    private static final Encoder MIME_ENCODER = new Encoder(BASIC_ALPHABET, CRLF, MIME_LINE, true);
    private static final Decoder DECODER = new Decoder(BASIC_VALUES, false);
    private static final Decoder URL_DECODER = new Decoder(URL_VALUES, false);
    private static final Decoder MIME_DECODER = new Decoder(BASIC_VALUES, true);

    private TBase64() {}

    public static Encoder getEncoder() {
        return ENCODER;
    }

    public static Encoder getUrlEncoder() {
        return URL_ENCODER;
    }

    public static Encoder getMimeEncoder() {
        return MIME_ENCODER;
    }

    /**
     * A MIME encoder with lines of at most {@code lineLength} characters (rounded down to a multiple
     * of four; none at all if that leaves nothing), separated by {@code lineSeparator}.
     */
    public static Encoder getMimeEncoder(int lineLength, byte[] lineSeparator) {
        Objects.requireNonNull(lineSeparator);
        for (byte b : lineSeparator) {
            if (BASIC_VALUES[b & 0xFF] >= 0 || b == '=') {
                throw new IllegalArgumentException(
                        "Illegal base64 line separator character 0x" + Integer.toHexString(b & 0xFF));
            }
        }
        int line = lineLength & ~3;
        if (line <= 0) {
            return ENCODER;
        }
        return new Encoder(BASIC_ALPHABET, lineSeparator.clone(), line, true);
    }

    public static Decoder getDecoder() {
        return DECODER;
    }

    public static Decoder getUrlDecoder() {
        return URL_DECODER;
    }

    public static Decoder getMimeDecoder() {
        return MIME_DECODER;
    }

    private static int[] values(byte[] alphabet) {
        int[] values = new int[256];
        Arrays.fill(values, -1);
        for (int i = 0; i < alphabet.length; i++) {
            values[alphabet[i]] = i;
        }
        return values;
    }

    /** Encodes bytes into Base64 text, as bytes of ISO-8859-1. Immutable, so safe on any thread. */
    public static final class Encoder {

        private final byte[] alphabet;
        private final byte @Nullable [] separator;
        /** Characters a line, a multiple of four; -1 for one line. */
        private final int lineMax;

        private final boolean padding;

        private Encoder(byte[] alphabet, byte @Nullable [] separator, int lineMax, boolean padding) {
            this.alphabet = alphabet;
            this.separator = separator;
            this.lineMax = lineMax;
            this.padding = padding;
        }

        /** This encoder without the {@code =} padding at the end. */
        public Encoder withoutPadding() {
            return padding ? new Encoder(alphabet, separator, lineMax, false) : this;
        }

        private int encodedLength(int length) {
            long chars = (long) length / 3 * 4;
            int rest = length % 3;
            if (rest != 0) {
                chars += padding ? 4 : rest + 1;
            }
            byte[] sep = separator;
            if (sep != null && lineMax > 0 && chars > 0) {
                chars += (chars - 1) / lineMax * sep.length;
            }
            if (chars > Integer.MAX_VALUE - 8) {
                throw new OutOfMemoryError("Encoded size is too large");
            }
            return (int) chars;
        }

        public byte[] encode(byte[] src) {
            byte[] dst = new byte[encodedLength(src.length)];
            int written = encode(src, 0, src.length, dst, 0);
            return written == dst.length ? dst : Arrays.copyOf(dst, written);
        }

        public int encode(byte[] src, byte[] dst) {
            if (dst.length < encodedLength(src.length)) {
                throw new IllegalArgumentException("Output byte array is too small for encoding all input bytes");
            }
            return encode(src, 0, src.length, dst, 0);
        }

        public String encodeToString(byte[] src) {
            byte[] encoded = encode(src);
            return new String(encoded, java.nio.charset.StandardCharsets.ISO_8859_1);
        }

        public ByteBuffer encode(ByteBuffer buffer) {
            byte[] src = new byte[buffer.remaining()];
            buffer.get(src);
            return ByteBuffer.wrap(encode(src));
        }

        /** Encodes {@code src[from, to)} into {@code dst} from {@code at}; the bytes written. */
        private int encode(byte[] src, int from, int to, byte[] dst, int at) {
            int start = at;
            int line = 0;
            int full = from + (to - from) / 3 * 3;
            byte[] sep = separator;
            for (int i = from; i < full; i += 3) {
                if (sep != null && lineMax > 0 && line == lineMax) {
                    System.arraycopy(sep, 0, dst, at, sep.length);
                    at += sep.length;
                    line = 0;
                }
                int bits = (src[i] & 0xFF) << 16 | (src[i + 1] & 0xFF) << 8 | (src[i + 2] & 0xFF);
                dst[at++] = alphabet[bits >>> 18];
                dst[at++] = alphabet[(bits >>> 12) & 0x3F];
                dst[at++] = alphabet[(bits >>> 6) & 0x3F];
                dst[at++] = alphabet[bits & 0x3F];
                line += 4;
            }
            int rest = to - full;
            if (rest > 0) {
                if (sep != null && lineMax > 0 && line == lineMax) {
                    System.arraycopy(sep, 0, dst, at, sep.length);
                    at += sep.length;
                }
                at = tail(src, full, rest, dst, at);
            }
            return at - start;
        }

        /** The last one or two bytes' characters, padded if this encoder pads. */
        private int tail(byte[] src, int i, int rest, byte[] dst, int at) {
            int b0 = src[i] & 0xFF;
            dst[at++] = alphabet[b0 >>> 2];
            if (rest == 1) {
                dst[at++] = alphabet[(b0 << 4) & 0x3F];
                if (padding) {
                    dst[at++] = '=';
                    dst[at++] = '=';
                }
            } else {
                int b1 = src[i + 1] & 0xFF;
                dst[at++] = alphabet[((b0 << 4) & 0x3F) | (b1 >>> 4)];
                dst[at++] = alphabet[(b1 << 2) & 0x3F];
                if (padding) {
                    dst[at++] = '=';
                }
            }
            return at;
        }

        /**
         * A stream that encodes what's written to it into {@code out}; closing it writes the last
         * characters and closes {@code out}.
         */
        public OutputStream wrap(OutputStream out) {
            Objects.requireNonNull(out);
            return new EncodingStream(out);
        }

        private final class EncodingStream extends FilterOutputStream {
            private final byte[] pending = new byte[3];
            private final byte[] chars = new byte[4];
            private int count;
            private int line;
            private boolean closed;

            EncodingStream(OutputStream out) {
                super(out);
            }

            @Override
            public void write(int b) throws IOException {
                write(new byte[] {(byte) b}, 0, 1);
            }

            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                if (closed) {
                    throw new IOException("Stream is closed");
                }
                Objects.checkFromIndexSize(off, len, b.length);
                for (int i = 0; i < len; i++) {
                    pending[count++] = b[off + i];
                    if (count == 3) {
                        separate();
                        encode(pending, 0, 3, chars, 0);
                        out.write(chars, 0, 4);
                        line += 4;
                        count = 0;
                    }
                }
            }

            private void separate() throws IOException {
                byte[] sep = separator;
                if (sep != null && lineMax > 0 && line == lineMax) {
                    out.write(sep);
                    line = 0;
                }
            }

            @Override
            public void close() throws IOException {
                if (closed) {
                    return;
                }
                closed = true;
                if (count > 0) {
                    separate();
                    int n = tail(pending, 0, count, chars, 0);
                    out.write(chars, 0, n);
                }
                out.close();
            }
        }
    }

    /**
     * Decodes Base64 text. The basic and URL decoders refuse any character outside their alphabet;
     * the MIME decoder skips them (line breaks, and anything else). Immutable, so safe on any thread.
     */
    public static final class Decoder {

        private final int[] values;
        private final boolean mime;

        private Decoder(int[] values, boolean mime) {
            this.values = values;
            this.mime = mime;
        }

        public byte[] decode(byte[] src) {
            return decode(src, 0, src.length);
        }

        public byte[] decode(String src) {
            return decode(src.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        }

        public int decode(byte[] src, byte[] dst) {
            byte[] decoded = decode(src);
            if (dst.length < decoded.length) {
                throw new IllegalArgumentException("Output byte array is too small for decoding all input bytes");
            }
            System.arraycopy(decoded, 0, dst, 0, decoded.length);
            return decoded.length;
        }

        /** Decodes the buffer's remaining bytes; on failure its position is left where it was. */
        public ByteBuffer decode(ByteBuffer buffer) {
            int position = buffer.position();
            byte[] src = new byte[buffer.remaining()];
            buffer.get(src);
            try {
                return ByteBuffer.wrap(decode(src));
            } catch (IllegalArgumentException e) {
                buffer.position(position);
                throw e;
            }
        }

        /**
         * A stream of what {@code in} decodes to. It reads all of {@code in} at its first read: what
         * it's used for here is small.
         */
        public InputStream wrap(InputStream in) {
            Objects.requireNonNull(in);
            return new DecodingStream(in);
        }

        private byte[] decode(byte[] src, int from, int to) {
            byte[] out = new byte[(int) Math.min(Integer.MAX_VALUE - 8, ((long) (to - from) + 3) / 4 * 3)];
            int at = 0;
            int bits = 0;
            int shift = 18;
            int i = from;
            while (i < to) {
                int b = src[i++] & 0xFF;
                if (b == '=') {
                    // Padding ends the data: two characters of a unit need "==", three need "=".
                    if ((shift == 6 && (i == to || src[i++] != '=')) || shift == 18) {
                        throw new IllegalArgumentException("Input byte array has wrong 4-byte ending unit");
                    }
                    break;
                }
                int value = values[b];
                if (value < 0) {
                    if (mime) {
                        continue;
                    }
                    throw new IllegalArgumentException("Illegal base64 character " + Integer.toHexString(b));
                }
                bits |= value << shift;
                shift -= 6;
                if (shift < 0) {
                    out[at++] = (byte) (bits >> 16);
                    out[at++] = (byte) (bits >> 8);
                    out[at++] = (byte) bits;
                    shift = 18;
                    bits = 0;
                }
            }
            if (shift == 6) {
                out[at++] = (byte) (bits >> 16);
            } else if (shift == 0) {
                out[at++] = (byte) (bits >> 16);
                out[at++] = (byte) (bits >> 8);
            } else if (shift == 12) {
                throw new IllegalArgumentException("Last unit does not have enough valid bits");
            }
            // After the end only what the MIME decoder skips may follow.
            while (i < to) {
                if (mime && values[src[i] & 0xFF] < 0) {
                    i++;
                    continue;
                }
                throw new IllegalArgumentException("Input byte array has incorrect ending byte at " + i);
            }
            return at == out.length ? out : Arrays.copyOf(out, at);
        }

        private final class DecodingStream extends InputStream {
            private final InputStream in;
            private byte @Nullable [] decoded;
            private int at;
            private boolean closed;

            DecodingStream(InputStream in) {
                this.in = in;
            }

            private byte[] decoded() throws IOException {
                if (closed) {
                    throw new IOException("Stream is closed");
                }
                byte[] bytes = decoded;
                if (bytes == null) {
                    try {
                        bytes = decode(in.readAllBytes());
                    } catch (IllegalArgumentException e) {
                        throw new IOException(e.getMessage(), e);
                    }
                    decoded = bytes;
                }
                return bytes;
            }

            @Override
            public int read() throws IOException {
                byte[] bytes = decoded();
                return at < bytes.length ? bytes[at++] & 0xFF : -1;
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                Objects.checkFromIndexSize(off, len, b.length);
                byte[] bytes = decoded();
                if (len == 0) {
                    return 0;
                }
                if (at >= bytes.length) {
                    return -1;
                }
                int n = Math.min(len, bytes.length - at);
                System.arraycopy(bytes, at, b, off, n);
                at += n;
                return n;
            }

            @Override
            public int available() throws IOException {
                return closed ? 0 : decoded == null ? 0 : decoded.length - at;
            }

            @Override
            public void close() throws IOException {
                if (!closed) {
                    closed = true;
                    in.close();
                }
            }
        }
    }
}
