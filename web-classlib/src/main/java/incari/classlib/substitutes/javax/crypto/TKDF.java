package incari.classlib.substitutes.javax.crypto;

import incari.classlib.substitutes.java.security.TInvalidAlgorithmParameterException;
import incari.classlib.substitutes.java.security.spec.TAlgorithmParameterSpec;
import incari.classlib.substitutes.javax.crypto.spec.THKDFParameterSpec;
import incari.classlib.substitutes.javax.crypto.spec.TSecretKeySpec;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;
import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.generators.HKDFBytesGenerator;
import org.bouncycastle.crypto.params.HKDFParameters;

/**
 * {@code javax.crypto.KDF}, which TeaVM lacks, for HKDF-SHA256 only: 26.4's login key exchange
 * derives its stream and signing keys with it (RFC 5869, with Bouncy Castle; ADR 0070).
 */
public final class TKDF {

    private TKDF() {}

    public static TKDF getInstance(String algorithm) throws NoSuchAlgorithmException {
        if (!algorithm.toUpperCase(Locale.ROOT).equals("HKDF-SHA256")) {
            throw new NoSuchAlgorithmException(algorithm + " KDF not available");
        }
        return new TKDF();
    }

    public String getAlgorithm() {
        return "HKDF-SHA256";
    }

    /** The derived bytes as a key for {@code alg} (AES and HmacSHA256 in the key exchange). */
    public TSecretKey deriveKey(String alg, TAlgorithmParameterSpec derivationSpec)
            throws TInvalidAlgorithmParameterException, NoSuchAlgorithmException {
        if (alg.isEmpty()) {
            throw new NoSuchAlgorithmException("No algorithm for the derived key");
        }
        return new TSecretKeySpec(deriveData(derivationSpec), alg);
    }

    public byte[] deriveData(TAlgorithmParameterSpec derivationSpec) throws TInvalidAlgorithmParameterException {
        HKDFBytesGenerator generator = new HKDFBytesGenerator(new SHA256Digest());
        int hashLength = 32;
        if (derivationSpec instanceof THKDFParameterSpec.ExtractThenExpand both) {
            byte[] out = new byte[checkLength(both.length(), hashLength)];
            generator.init(new HKDFParameters(joined(both.ikms()), joined(both.salts()), both.info()));
            generator.generateBytes(out, 0, out.length);
            return out;
        }
        if (derivationSpec instanceof THKDFParameterSpec.Extract extract) {
            return generator.extractPRK(joined(extract.salts()), joined(extract.ikms()));
        }
        if (derivationSpec instanceof THKDFParameterSpec.Expand expand) {
            byte[] out = new byte[checkLength(expand.length(), hashLength)];
            generator.init(HKDFParameters.skipExtractParameters(expand.prk().getEncoded(), expand.info()));
            generator.generateBytes(out, 0, out.length);
            return out;
        }
        throw new TInvalidAlgorithmParameterException("Not an HKDF parameter spec");
    }

    /** The parts of the key material or the salt, one after another (empty: none, which HKDF pads). */
    private static byte[] joined(List<TSecretKey> parts) {
        int length = 0;
        for (TSecretKey part : parts) {
            length += part.getEncoded().length;
        }
        byte[] joined = new byte[length];
        int at = 0;
        for (TSecretKey part : parts) {
            byte[] bytes = part.getEncoded();
            System.arraycopy(bytes, 0, joined, at, bytes.length);
            at += bytes.length;
        }
        return joined;
    }

    private static int checkLength(int length, int hashLength) throws TInvalidAlgorithmParameterException {
        if (length <= 0 || length > 255 * hashLength) {
            throw new TInvalidAlgorithmParameterException("HKDF can't make " + length + " bytes");
        }
        return length;
    }
}
