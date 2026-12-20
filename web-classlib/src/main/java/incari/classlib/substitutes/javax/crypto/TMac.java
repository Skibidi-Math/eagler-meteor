package incari.classlib.substitutes.javax.crypto;

import incari.classlib.substitutes.java.security.TInvalidAlgorithmParameterException;
import incari.classlib.substitutes.java.security.TInvalidKeyException;
import incari.classlib.substitutes.java.security.TKey;
import incari.classlib.substitutes.java.security.spec.TAlgorithmParameterSpec;
import java.nio.ByteBuffer;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.macs.HMac;
import org.bouncycastle.crypto.params.KeyParameter;
import org.jspecify.annotations.Nullable;

/**
 * {@code javax.crypto.Mac}, which TeaVM lacks, for HmacSHA256 only: 26.4's login key exchange
 * signs both sides' keys with it (ADR 0070).
 */
public class TMac {

    private final HMac mac = new HMac(new SHA256Digest());
    private boolean initialized;

    private TMac() {}

    public static TMac getInstance(String algorithm) throws NoSuchAlgorithmException {
        if (!algorithm.toUpperCase(Locale.ROOT).equals("HMACSHA256")) {
            throw new NoSuchAlgorithmException(algorithm + " Mac not available");
        }
        return new TMac();
    }

    public final String getAlgorithm() {
        return "HmacSHA256";
    }

    public final int getMacLength() {
        return mac.getMacSize();
    }

    public final void init(TKey key) throws TInvalidKeyException {
        byte[] bytes = key.getEncoded();
        if (bytes == null || !"RAW".equals(key.getFormat())) {
            throw new TInvalidKeyException("HMAC needs a secret key");
        }
        mac.init(new KeyParameter(bytes));
        initialized = true;
    }

    public final void init(TKey key, @Nullable TAlgorithmParameterSpec params)
            throws TInvalidKeyException, TInvalidAlgorithmParameterException {
        if (params != null) {
            throw new TInvalidAlgorithmParameterException("HMAC takes no parameters");
        }
        init(key);
    }

    public final void update(byte input) {
        check();
        mac.update(input);
    }

    public final void update(byte[] input) {
        update(input, 0, input.length);
    }

    public final void update(byte[] input, int offset, int len) {
        check();
        mac.update(input, offset, len);
    }

    public final void update(ByteBuffer input) {
        check();
        while (input.hasRemaining()) {
            mac.update(input.get());
        }
    }

    public final byte[] doFinal() {
        check();
        byte[] result = new byte[mac.getMacSize()];
        mac.doFinal(result, 0);
        return result;
    }

    public final byte[] doFinal(byte[] input) {
        update(input);
        return doFinal();
    }

    public final void reset() {
        mac.reset();
    }

    private void check() {
        if (!initialized) {
            throw new IllegalStateException("MAC not initialized");
        }
    }
}
