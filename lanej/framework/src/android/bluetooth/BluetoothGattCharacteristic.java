package android.bluetooth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A GATT characteristic: a UUID, properties, permissions, a value and its descriptors. */
public class BluetoothGattCharacteristic {
    public static final int PROPERTY_BROADCAST = 0x01;
    public static final int PROPERTY_READ = 0x02;
    public static final int PROPERTY_WRITE_NO_RESPONSE = 0x04;
    public static final int PROPERTY_WRITE = 0x08;
    public static final int PROPERTY_NOTIFY = 0x10;
    public static final int PROPERTY_INDICATE = 0x20;
    public static final int PROPERTY_SIGNED_WRITE = 0x40;
    public static final int PROPERTY_EXTENDED_PROPS = 0x80;
    public static final int PERMISSION_READ = 0x01;
    public static final int PERMISSION_READ_ENCRYPTED = 0x02;
    public static final int PERMISSION_WRITE = 0x10;
    public static final int PERMISSION_WRITE_ENCRYPTED = 0x20;
    public static final int WRITE_TYPE_DEFAULT = 0x02;
    public static final int WRITE_TYPE_NO_RESPONSE = 0x01;
    public static final int WRITE_TYPE_SIGNED = 0x04;
    public static final int FORMAT_UINT8 = 0x11;
    public static final int FORMAT_UINT16 = 0x12;
    public static final int FORMAT_UINT32 = 0x14;
    public static final int FORMAT_SINT8 = 0x21;
    public static final int FORMAT_SINT16 = 0x22;
    public static final int FORMAT_SINT32 = 0x24;
    public static final int FORMAT_SFLOAT = 0x32;
    public static final int FORMAT_FLOAT = 0x34;

    private final UUID mUuid;
    private final int mProperties;
    private final int mPermissions;
    private int mWriteType = WRITE_TYPE_DEFAULT;
    private byte[] mValue;
    private BluetoothGattService mService;
    private final List<BluetoothGattDescriptor> mDescriptors = new ArrayList<>();

    public BluetoothGattCharacteristic(UUID uuid, int properties, int permissions) {
        mUuid = uuid;
        mProperties = properties;
        mPermissions = permissions;
    }

    public UUID getUuid() { return mUuid; }
    public int getProperties() { return mProperties; }
    public int getPermissions() { return mPermissions; }
    public int getInstanceId() { return 0; }
    public int getWriteType() { return mWriteType; }
    public void setWriteType(int writeType) { mWriteType = writeType; }
    public BluetoothGattService getService() { return mService; }
    void setService(BluetoothGattService service) { mService = service; }
    public List<BluetoothGattDescriptor> getDescriptors() { return mDescriptors; }

    public boolean addDescriptor(BluetoothGattDescriptor descriptor) {
        mDescriptors.add(descriptor);
        descriptor.setCharacteristic(this);
        return true;
    }

    public BluetoothGattDescriptor getDescriptor(UUID uuid) {
        for (BluetoothGattDescriptor d : mDescriptors) {
            if (d.getUuid().equals(uuid)) return d;
        }
        return null;
    }

    @Deprecated public byte[] getValue() { return mValue; }
    @Deprecated public boolean setValue(byte[] value) { mValue = value; return true; }
    @Deprecated public boolean setValue(String value) { mValue = value.getBytes(java.nio.charset.StandardCharsets.UTF_8); return true; }

    @Deprecated
    public String getStringValue(int offset) {
        if (mValue == null || offset > mValue.length) return null;
        return new String(mValue, offset, mValue.length - offset, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** The value at offset in the given integer format (little-endian), or null past the end. */
    @Deprecated
    public Integer getIntValue(int formatType, int offset) {
        int size = formatType & 0xF;
        if (mValue == null || offset + size > mValue.length) return null;
        long v = 0;
        for (int i = size - 1; i >= 0; i--) v = (v << 8) | (mValue[offset + i] & 0xFF);
        boolean signed = (formatType & 0x20) != 0;
        if (signed && size < 4 && (v & (1L << (size * 8 - 1))) != 0) v -= 1L << (size * 8);
        return (int) v;
    }
}
