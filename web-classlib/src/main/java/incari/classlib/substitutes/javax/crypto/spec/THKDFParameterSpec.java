package incari.classlib.substitutes.javax.crypto.spec;

import incari.classlib.substitutes.java.security.spec.TAlgorithmParameterSpec;
import incari.classlib.substitutes.javax.crypto.TSecretKey;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * {@code javax.crypto.spec.HKDFParameterSpec}, which TeaVM lacks: what {@code KDF}'s HKDF extracts
 * from (input key material and salt, each given in parts that are joined) and expands into (an
 * info string and a length). 26.4's login key exchange extracts once and expands four times from
 * the same builder, so a builder's specs share nothing it changes later.
 */
public interface THKDFParameterSpec extends TAlgorithmParameterSpec {

    static Builder ofExtract() {
        return new Builder();
    }

    static Expand expandOnly(TSecretKey prk, byte @Nullable [] info, int length) {
        if (prk == null) {
            throw new NullPointerException("prk");
        }
        return new Expand(prk, info, length);
    }

    /** Collects the extract step's parts. */
    final class Builder {

        private final List<TSecretKey> ikms = new ArrayList<>();
        private final List<TSecretKey> salts = new ArrayList<>();

        private Builder() {}

        public Builder addIKM(TSecretKey ikm) {
            ikms.add(ikm);
            return this;
        }

        public Builder addIKM(byte[] ikm) {
            if (ikm.length > 0) {
                ikms.add(new TSecretKeySpec(ikm, "Generic"));
            }
            return this;
        }

        public Builder addSalt(TSecretKey salt) {
            salts.add(salt);
            return this;
        }

        public Builder addSalt(byte[] salt) {
            if (salt.length > 0) {
                salts.add(new TSecretKeySpec(salt, "Generic"));
            }
            return this;
        }

        public Extract extractOnly() {
            return new Extract(List.copyOf(ikms), List.copyOf(salts));
        }

        public ExtractThenExpand thenExpand(byte @Nullable [] info, int length) {
            return new ExtractThenExpand(List.copyOf(ikms), List.copyOf(salts), info, length);
        }
    }

    /** Extract only: the pseudorandom key. */
    final class Extract implements THKDFParameterSpec {

        private final List<TSecretKey> ikms;
        private final List<TSecretKey> salts;

        private Extract(List<TSecretKey> ikms, List<TSecretKey> salts) {
            this.ikms = ikms;
            this.salts = salts;
        }

        public List<TSecretKey> ikms() {
            return ikms;
        }

        public List<TSecretKey> salts() {
            return salts;
        }
    }

    /** Expand only, from a pseudorandom key. */
    final class Expand implements THKDFParameterSpec {

        private final TSecretKey prk;
        private final byte[] info;
        private final int length;

        private Expand(TSecretKey prk, byte @Nullable [] info, int length) {
            this.prk = prk;
            this.info = info == null ? new byte[0] : info.clone();
            this.length = length;
        }

        public TSecretKey prk() {
            return prk;
        }

        public byte[] info() {
            return info.clone();
        }

        public int length() {
            return length;
        }
    }

    /** Extract, then expand the result. */
    final class ExtractThenExpand implements THKDFParameterSpec {

        private final List<TSecretKey> ikms;
        private final List<TSecretKey> salts;
        private final byte[] info;
        private final int length;

        private ExtractThenExpand(List<TSecretKey> ikms, List<TSecretKey> salts, byte @Nullable [] info, int length) {
            this.ikms = ikms;
            this.salts = salts;
            this.info = info == null ? new byte[0] : info.clone();
            this.length = length;
        }

        public List<TSecretKey> ikms() {
            return ikms;
        }

        public List<TSecretKey> salts() {
            return salts;
        }

        public byte[] info() {
            return info.clone();
        }

        public int length() {
            return length;
        }
    }
}
