package android.bluetooth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A GATT client connection. None is ever opened here (BluetoothDevice.connectGatt returns
 * null); the class carries the constants apps use and the methods they link against.
 */
public final class BluetoothGatt implements BluetoothProfile {
    public static final int GATT_SUCCESS = 0;
    public static final int GATT_READ_NOT_PERMITTED = 0x2;
    public static final int GATT_WRITE_NOT_PERMITTED = 0x3;
    public static final int GATT_INSUFFICIENT_AUTHENTICATION = 0x5;
    public static final int GATT_REQUEST_NOT_SUPPORTED = 0x6;
    public static final int GATT_INSUFFICIENT_ENCRYPTION = 0xf;
    public static final int GATT_INVALID_OFFSET = 0x7;
    public static final int GATT_INSUFFICIENT_AUTHORIZATION = 0x8;
    public static final int GATT_INVALID_ATTRIBUTE_LENGTH = 0xd;
    public static final int GATT_CONNECTION_CONGESTED = 0x8f;
    public static final int GATT_CONNECTION_TIMEOUT = 0x93;
    public static final int GATT_FAILURE = 0x101;
    public static final int CONNECTION_PRIORITY_BALANCED = 0;
    public static final int CONNECTION_PRIORITY_HIGH = 1;
    public static final int CONNECTION_PRIORITY_LOW_POWER = 2;

    private final BluetoothDevice mDevice;

    BluetoothGatt(BluetoothDevice device) {
        mDevice = device;
    }

    public BluetoothDevice getDevice() { return mDevice; }
    public boolean connect() { return false; }
    public void disconnect() {}
    public void close() {}
    public boolean discoverServices() { return false; }
    public List<BluetoothGattService> getServices() { return new ArrayList<>(); }
    public BluetoothGattService getService(UUID uuid) { return null; }
    public boolean readCharacteristic(BluetoothGattCharacteristic characteristic) { return false; }
    @Deprecated public boolean writeCharacteristic(BluetoothGattCharacteristic characteristic) { return false; }
    public int writeCharacteristic(BluetoothGattCharacteristic characteristic, byte[] value, int writeType) {
        return GATT_FAILURE;
    }
    public boolean readDescriptor(BluetoothGattDescriptor descriptor) { return false; }
    @Deprecated public boolean writeDescriptor(BluetoothGattDescriptor descriptor) { return false; }
    public int writeDescriptor(BluetoothGattDescriptor descriptor, byte[] value) { return GATT_FAILURE; }
    public boolean setCharacteristicNotification(BluetoothGattCharacteristic characteristic, boolean enable) {
        return false;
    }
    public boolean readRemoteRssi() { return false; }
    public boolean requestMtu(int mtu) { return false; }
    public boolean requestConnectionPriority(int connectionPriority) { return false; }
    public void setPreferredPhy(int txPhy, int rxPhy, int phyOptions) {}
    public void readPhy() {}
    public boolean beginReliableWrite() { return false; }
    public boolean executeReliableWrite() { return false; }
    public void abortReliableWrite() {}

    @Override public List<BluetoothDevice> getConnectedDevices() { throw new UnsupportedOperationException(); }
    @Override public List<BluetoothDevice> getDevicesMatchingConnectionStates(int[] states) {
        throw new UnsupportedOperationException();
    }
    @Override public int getConnectionState(BluetoothDevice device) { throw new UnsupportedOperationException(); }
}
