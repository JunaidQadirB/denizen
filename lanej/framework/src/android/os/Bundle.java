package android.os;

import android.util.Size;
import android.util.SparseArray;
import java.io.Serializable;
import java.util.ArrayList;

/** A string-keyed bag of values, kept in memory (nothing is parceled within one process). */
public final class Bundle extends BaseBundle implements Cloneable, Parcelable {
    public static final Bundle EMPTY = new Bundle();

    public static final Parcelable.Creator<Bundle> CREATOR = new Parcelable.Creator<Bundle>() {
        @Override public Bundle createFromParcel(Parcel in) { return in.readBundle(); }
        @Override public Bundle[] newArray(int size) { return new Bundle[size]; }
    };

    public Bundle() {}

    public Bundle(int capacity) {}

    public Bundle(ClassLoader loader) {}

    public Bundle(Bundle other) {
        super(other);
    }

    public Bundle(PersistableBundle other) {
        super(other);
    }

    public void setClassLoader(ClassLoader loader) {}
    public ClassLoader getClassLoader() { return Bundle.class.getClassLoader(); }

    @Override
    public Object clone() { return new Bundle(this); }

    public Bundle deepCopy() { return new Bundle(this); }

    public void putAll(Bundle other) { mMap.putAll(other.mMap); }
    public boolean hasFileDescriptors() { return false; }

    public void putByte(String key, byte value) { mMap.put(key, value); }
    public void putChar(String key, char value) { mMap.put(key, value); }
    public void putShort(String key, short value) { mMap.put(key, value); }
    public void putFloat(String key, float value) { mMap.put(key, value); }
    public void putCharSequence(String key, CharSequence value) { mMap.put(key, value); }
    public void putParcelable(String key, Parcelable value) { mMap.put(key, value); }
    public void putSize(String key, Size value) { mMap.put(key, value); }
    public void putParcelableArray(String key, Parcelable[] value) { mMap.put(key, value); }
    public void putParcelableArrayList(String key, ArrayList<? extends Parcelable> value) { mMap.put(key, value); }
    public void putSparseParcelableArray(String key, SparseArray<? extends Parcelable> value) { mMap.put(key, value); }
    public void putIntegerArrayList(String key, ArrayList<Integer> value) { mMap.put(key, value); }
    public void putStringArrayList(String key, ArrayList<String> value) { mMap.put(key, value); }
    public void putCharSequenceArrayList(String key, ArrayList<CharSequence> value) { mMap.put(key, value); }
    public void putSerializable(String key, Serializable value) { mMap.put(key, value); }
    public void putByteArray(String key, byte[] value) { mMap.put(key, value); }
    public void putShortArray(String key, short[] value) { mMap.put(key, value); }
    public void putCharArray(String key, char[] value) { mMap.put(key, value); }
    public void putFloatArray(String key, float[] value) { mMap.put(key, value); }
    public void putCharSequenceArray(String key, CharSequence[] value) { mMap.put(key, value); }
    public void putBundle(String key, Bundle value) { mMap.put(key, value); }
    public void putBinder(String key, IBinder value) { mMap.put(key, value); }

    public byte getByte(String key) { return getByte(key, (byte) 0); }
    public Byte getByte(String key, byte defaultValue) { Byte v = typed(key, Byte.class); return v != null ? v : defaultValue; }
    public char getChar(String key) { return getChar(key, (char) 0); }
    public char getChar(String key, char defaultValue) { Character v = typed(key, Character.class); return v != null ? v : defaultValue; }
    public short getShort(String key) { return getShort(key, (short) 0); }
    public short getShort(String key, short defaultValue) { Short v = typed(key, Short.class); return v != null ? v : defaultValue; }
    public float getFloat(String key) { return getFloat(key, 0f); }
    public float getFloat(String key, float defaultValue) { Float v = typed(key, Float.class); return v != null ? v : defaultValue; }
    public CharSequence getCharSequence(String key) { return typed(key, CharSequence.class); }

    public CharSequence getCharSequence(String key, CharSequence defaultValue) {
        CharSequence v = getCharSequence(key);
        return v != null ? v : defaultValue;
    }

    public Size getSize(String key) { return typed(key, Size.class); }
    public Bundle getBundle(String key) { return typed(key, Bundle.class); }
    public IBinder getBinder(String key) { return typed(key, IBinder.class); }

    @SuppressWarnings("unchecked")
    public <T extends Parcelable> T getParcelable(String key) { return (T) typed(key, Parcelable.class); }

    public <T> T getParcelable(String key, Class<T> clazz) { return typed(key, clazz); }
    public Parcelable[] getParcelableArray(String key) { return typed(key, Parcelable[].class); }

    @SuppressWarnings("unchecked")
    public <T extends Parcelable> ArrayList<T> getParcelableArrayList(String key) { return typed(key, ArrayList.class); }

    @SuppressWarnings("unchecked")
    public <T extends Parcelable> SparseArray<T> getSparseParcelableArray(String key) { return typed(key, SparseArray.class); }

    public Serializable getSerializable(String key) { return typed(key, Serializable.class); }
    public <T extends Serializable> T getSerializable(String key, Class<T> clazz) { return typed(key, clazz); }

    @SuppressWarnings("unchecked")
    public ArrayList<Integer> getIntegerArrayList(String key) { return typed(key, ArrayList.class); }

    @SuppressWarnings("unchecked")
    public ArrayList<String> getStringArrayList(String key) { return typed(key, ArrayList.class); }

    @SuppressWarnings("unchecked")
    public ArrayList<CharSequence> getCharSequenceArrayList(String key) { return typed(key, ArrayList.class); }

    public byte[] getByteArray(String key) { return typed(key, byte[].class); }
    public short[] getShortArray(String key) { return typed(key, short[].class); }
    public char[] getCharArray(String key) { return typed(key, char[].class); }
    public float[] getFloatArray(String key) { return typed(key, float[].class); }
    public CharSequence[] getCharSequenceArray(String key) { return typed(key, CharSequence[].class); }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) { dest.writeBundle(this); }

    @Override
    public String toString() { return "Bundle" + mMap; }
}
