package android.bluetooth;

import java.util.ArrayList;
import java.util.List;

/**
 * The Bluetooth service, as on an Android device without Bluetooth: the service exists but has
 * no adapter (getAdapter() and BluetoothAdapter.getDefaultAdapter() are null), so apps take the
 * path they take on such devices. The Mac's Bluetooth is not offered to apps.
 */
public final class BluetoothManager {
    /** @hide */
    public BluetoothManager() {}

    public BluetoothAdapter getAdapter() { return null; }

    public int getConnectionState(BluetoothDevice device, int profile) { return BluetoothProfile.STATE_DISCONNECTED; }
    public List<BluetoothDevice> getConnectedDevices(int profile) { return new ArrayList<>(); }

    public List<BluetoothDevice> getDevicesMatchingConnectionStates(int profile, int[] states) {
        return new ArrayList<>();
    }

    /** No adapter, so no GATT server: null, as Android returns when Bluetooth is unavailable. */
    public BluetoothGattServer openGattServer(android.content.Context context, BluetoothGattServerCallback callback) {
        return null;
    }
}
