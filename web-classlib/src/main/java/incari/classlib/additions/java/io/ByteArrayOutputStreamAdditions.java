package incari.classlib.additions.java.io;

import incari.classlib.InstanceMethod;
import java.io.ByteArrayOutputStream;

/** {@code java.io.ByteArrayOutputStream} methods TeaVM lacks. ViaVersion's 26.4 session keys use it. */
public final class ByteArrayOutputStreamAdditions {

    private ByteArrayOutputStreamAdditions() {}

    /** Writes the whole array; unlike {@code write(byte[])} it declares no {@code IOException}. */
    @InstanceMethod
    public static void writeBytes(ByteArrayOutputStream self, byte[] b) {
        self.write(b, 0, b.length);
    }
}
