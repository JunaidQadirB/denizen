package android.os;

import java.util.ArrayList;
import java.util.List;

/**
 * A container of flattened values. Nothing leaves the process here, so a
 * Parcel is a list of Java values read back in order; it exists so that
 * Parcelable code (saved state, Bundles) runs unchanged.
 */
public final class Parcel {
    private final List<Object> mValues = new ArrayList<>();
    private int mPos;

    private Parcel() {}

    public static Parcel obtain() { return new Parcel(); }
    public void recycle() { mValues.clear(); mPos = 0; }
    public int dataSize() { return mValues.size(); }
    public int dataPosition() { return mPos; }
    public void setDataPosition(int pos) { mPos = pos; }
    public int dataAvail() { return mValues.size() - mPos; }

    private void put(Object v) { mValues.add(v); }

    private Object next() {
        return mPos < mValues.size() ? mValues.get(mPos++) : null;
    }

    public void writeInt(int v) { put(v); }

    /** AIDL framing: the interface name first, as a Proxy writes it and a Stub checks it. */
    public void writeInterfaceToken(String interfaceName) { put(interfaceName); }

    public void enforceInterface(String interfaceName) {
        Object token = next();
        if (interfaceName == null ? token != null : !interfaceName.equals(token)) {
            throw new SecurityException("Binder invocation to an incorrect interface: " + token + " != " + interfaceName);
        }
    }

    /** A reply's status: 0 for success, or the exception the call threw. */
    public void writeNoException() { put(0); }

    public void writeException(Exception e) { put(e); }

    public void readException() {
        Object v = next();
        if (v instanceof RuntimeException) throw (RuntimeException) v;
        if (v instanceof Exception) throw new RuntimeException((Exception) v);
    }

    /** @hide Android's reply codes, as DatabaseUtils writes them (writeInt(code); writeString(msg)). */
    public static final int EX_SECURITY = -1;
    public static final int EX_BAD_PARCELABLE = -2;
    public static final int EX_ILLEGAL_ARGUMENT = -3;
    public static final int EX_NULL_POINTER = -4;
    public static final int EX_ILLEGAL_STATE = -5;
    public static final int EX_NETWORK_MAIN_THREAD = -6;
    public static final int EX_UNSUPPORTED_OPERATION = -7;
    public static final int EX_SERVICE_SPECIFIC = -8;
    public static final int EX_PARCELABLE = -9;

    /** @hide The reply code an int-coded reply starts with: 0, or an EX_ code. */
    public final int readExceptionCode() { return readInt(); }

    /** @hide Throws the exception an EX_ code names, with msg. */
    public final void readException(int code, String msg) {
        switch (code) {
            case EX_SECURITY: throw new SecurityException(msg);
            case EX_BAD_PARCELABLE: throw new BadParcelableException(msg);
            case EX_ILLEGAL_ARGUMENT: throw new IllegalArgumentException(msg);
            case EX_NULL_POINTER: throw new NullPointerException(msg);
            case EX_ILLEGAL_STATE: throw new IllegalStateException(msg);
            case EX_NETWORK_MAIN_THREAD: throw new NetworkOnMainThreadException();
            case EX_UNSUPPORTED_OPERATION: throw new UnsupportedOperationException(msg);
            default: throw new RuntimeException("Unknown exception code: " + code + " msg " + msg);
        }
    }
    public void writeLong(long v) { put(v); }
    public void writeFloat(float v) { put(v); }
    public void writeDouble(double v) { put(v); }
    public void writeByte(byte v) { put(v); }
    public void writeString(String v) { put(v); }
    public void writeCharSequence(CharSequence v) { put(v); }
    public void writeBundle(Bundle v) { put(v == null ? null : new Bundle(v)); }
    public void writeIntArray(int[] v) { put(v == null ? null : v.clone()); }
    public void writeStringArray(String[] v) { put(v == null ? null : v.clone()); }
    public void writeByteArray(byte[] v) { put(v == null ? null : v.clone()); }
    public void writeValue(Object v) { put(v); }
    public void writeParcelable(Parcelable p, int flags) { put(p); }
    public void writeSerializable(java.io.Serializable s) { put(s); }
    public void writeStrongBinder(IBinder b) { put(b); }
    public void writeTypedList(List<? extends Parcelable> list) { put(list == null ? null : new ArrayList<>(list)); }
    public void writeStringList(List<String> list) { put(list == null ? null : new ArrayList<>(list)); }
    public void writeList(List<?> list) { put(list == null ? null : new ArrayList<>(list)); }
    public void writeBooleanArray(boolean[] v) { put(v == null ? null : v.clone()); }
    public void writeLongArray(long[] v) { put(v == null ? null : v.clone()); }

    public int readInt() { Object v = next(); return v instanceof Integer ? (Integer) v : 0; }
    public long readLong() { Object v = next(); return v instanceof Long ? (Long) v : 0L; }
    public float readFloat() { Object v = next(); return v instanceof Float ? (Float) v : 0f; }
    public double readDouble() { Object v = next(); return v instanceof Double ? (Double) v : 0.0; }
    public byte readByte() { Object v = next(); return v instanceof Byte ? (Byte) v : 0; }
    public String readString() { Object v = next(); return v instanceof String ? (String) v : null; }
    public CharSequence readCharSequence() { Object v = next(); return v instanceof CharSequence ? (CharSequence) v : null; }
    public Bundle readBundle() { Object v = next(); return v instanceof Bundle ? (Bundle) v : null; }
    public Bundle readBundle(ClassLoader loader) { return readBundle(); }
    public int[] createIntArray() { return (int[]) next(); }
    public String[] createStringArray() { return (String[]) next(); }
    public byte[] createByteArray() { return (byte[]) next(); }
    public boolean[] createBooleanArray() { return (boolean[]) next(); }
    public long[] createLongArray() { return (long[]) next(); }
    public Object readValue(ClassLoader loader) { return next(); }
    public IBinder readStrongBinder() { return (IBinder) next(); }
    public java.io.Serializable readSerializable() { return (java.io.Serializable) next(); }

    @SuppressWarnings("unchecked")
    public <T extends Parcelable> T readParcelable(ClassLoader loader) { return (T) next(); }

    @SuppressWarnings("unchecked")
    public <T> ArrayList<T> createTypedArrayList(Parcelable.Creator<T> c) { return (ArrayList<T>) next(); }

    @SuppressWarnings("unchecked")
    public ArrayList<String> createStringArrayList() { return (ArrayList<String>) next(); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public ArrayList readArrayList(ClassLoader loader) {
        Object v = next();
        return v instanceof List ? new ArrayList((List) v) : null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public void readList(List outVal, ClassLoader loader) {
        Object v = next();
        if (v instanceof List) outVal.addAll((List) v);
    }

    public void readIntArray(int[] val) {
        int[] v = (int[]) next();
        if (v != null) System.arraycopy(v, 0, val, 0, Math.min(v.length, val.length));
    }
}
