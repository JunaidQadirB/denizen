package android.bluetooth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A GATT server. None is ever opened here (BluetoothManager.openGattServer returns null). */
public final class BluetoothGattServer implements BluetoothProfile {
    private BluetoothGattServer() {}

    public void close() {}
    public boolean addService(BluetoothGattService service) { return false; }
    public boolean removeService(BluetoothGattService service) { return false; }
    public void clearServices() {}
    public List<BluetoothGattService> getServices() { return new ArrayList<>(); }
    public BluetoothGattService getService(UUID uuid) { return null; }
    public boolean connect(BluetoothDevice device, boolean autoConnect) { return false; }
    public void cancelConnection(BluetoothDevice device) {}
    public boolean sendResponse(BluetoothDevice device, int requestId, int status, int offset, byte[] value) {
        return false;
    }
    @Deprecated
    public boolean notifyCharacteristicChanged(BluetoothDevice device, BluetoothGattCharacteristic characteristic,
            boolean confirm) {
        return false;
    }

    @Override public List<BluetoothDevice> getConnectedDevices() { throw new UnsupportedOperationException(); }
    @Override public List<BluetoothDevice> getDevicesMatchingConnectionStates(int[] states) {
        throw new UnsupportedOperationException();
    }
    @Override public int getConnectionState(BluetoothDevice device) { throw new UnsupportedOperationException(); }
}
