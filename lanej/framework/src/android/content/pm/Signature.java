package android.content.pm;

import java.util.Arrays;

/** An APK signing certificate (DER bytes). */
public class Signature {
    private final byte[] mSignature;

    public Signature(byte[] signature) {
        mSignature = signature.clone();
    }

    public byte[] toByteArray() { return mSignature.clone(); }
    @Override public boolean equals(Object o) { return o instanceof Signature && Arrays.equals(mSignature, ((Signature) o).mSignature); }
    @Override public int hashCode() { return Arrays.hashCode(mSignature); }
}
