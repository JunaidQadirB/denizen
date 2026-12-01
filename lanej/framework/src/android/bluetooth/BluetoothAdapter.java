package android.bluetooth;

import android.bluetooth.le.BluetoothLeScanner;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;

/**
 * The local Bluetooth adapter. There is none here: getDefaultAdapter() returns null, as on an
 * Android device without Bluetooth, and no instance is ever made. The constants and methods are
 * for apps' code to link against.
 */
public final class BluetoothAdapter {
    public static final int ERROR = Integer.MIN_VALUE;
    public static final int STATE_OFF = 10;
    public static final int STATE_TURNING_ON = 11;
    public static final int STATE_ON = 12;
    public static final int STATE_TURNING_OFF = 13;
    public static final int STATE_DISCONNECTED = 0;
    public static final int STATE_CONNECTING = 1;
    public static final int STATE_CONNECTED = 2;
    public static final int STATE_DISCONNECTING = 3;
    public static final int SCAN_MODE_NONE = 20;
    public static final int SCAN_MODE_CONNECTABLE = 21;
    public static final int SCAN_MODE_CONNECTABLE_DISCOVERABLE = 23;
    public static final String ACTION_STATE_CHANGED = "android.bluetooth.adapter.action.STATE_CHANGED";
    public static final String EXTRA_STATE = "android.bluetooth.adapter.extra.STATE";
    public static final String EXTRA_PREVIOUS_STATE = "android.bluetooth.adapter.extra.PREVIOUS_STATE";
    public static final String ACTION_REQUEST_ENABLE = "android.bluetooth.adapter.action.REQUEST_ENABLE";
    public static final String ACTION_REQUEST_DISCOVERABLE = "android.bluetooth.adapter.action.REQUEST_DISCOVERABLE";
    public static final String EXTRA_DISCOVERABLE_DURATION = "android.bluetooth.adapter.extra.DISCOVERABLE_DURATION";
    public static final String ACTION_SCAN_MODE_CHANGED = "android.bluetooth.adapter.action.SCAN_MODE_CHANGED";
    public static final String EXTRA_SCAN_MODE = "android.bluetooth.adapter.extra.SCAN_MODE";
    public static final String EXTRA_PREVIOUS_SCAN_MODE = "android.bluetooth.adapter.extra.PREVIOUS_SCAN_MODE";
    public static final String ACTION_DISCOVERY_STARTED = "android.bluetooth.adapter.action.DISCOVERY_STARTED";
    public static final String ACTION_DISCOVERY_FINISHED = "android.bluetooth.adapter.action.DISCOVERY_FINISHED";
    public static final String ACTION_LOCAL_NAME_CHANGED = "android.bluetooth.adapter.action.LOCAL_NAME_CHANGED";
    public static final String EXTRA_LOCAL_NAME = "android.bluetooth.adapter.extra.LOCAL_NAME";
    public static final String ACTION_CONNECTION_STATE_CHANGED = "android.bluetooth.adapter.action.CONNECTION_STATE_CHANGED";
    public static final String EXTRA_CONNECTION_STATE = "android.bluetooth.adapter.extra.CONNECTION_STATE";
    public static final String EXTRA_PREVIOUS_CONNECTION_STATE = "android.bluetooth.adapter.extra.PREVIOUS_CONNECTION_STATE";

    private BluetoothAdapter() {}

    /** Null: this device has no Bluetooth adapter. */
    @Deprecated
    public static synchronized BluetoothAdapter getDefaultAdapter() { return null; }

    /** Android's check of a "00:11:22:AA:BB:CC" address (upper-case hex). */
    public static boolean checkBluetoothAddress(String address) {
        if (address == null || address.length() != 17) return false;
        for (int i = 0; i < 17; i++) {
            char c = address.charAt(i);
            if (i % 3 == 2) {
                if (c != ':') return false;
            } else if (!((c >= '0' && c <= '9') || (c >= 'A' && c <= 'F'))) {
                return false;
            }
        }
        return true;
    }

    public boolean isEnabled() { return false; }
    public int getState() { return STATE_OFF; }
    @Deprecated public boolean enable() { return false; }
    @Deprecated public boolean disable() { return false; }
    public String getAddress() { return "02:00:00:00:00:00"; }
    public String getName() { return null; }
    public boolean setName(String name) { return false; }
    public int getScanMode() { return SCAN_MODE_NONE; }
    public boolean startDiscovery() { return false; }
    public boolean cancelDiscovery() { return false; }
    public boolean isDiscovering() { return false; }
    public Set<BluetoothDevice> getBondedDevices() { return Collections.emptySet(); }
    public BluetoothDevice getRemoteDevice(String address) { return new BluetoothDevice(address); }
    public BluetoothDevice getRemoteDevice(byte[] address) {
        return new BluetoothDevice(String.format("%02X:%02X:%02X:%02X:%02X:%02X", address[0], address[1], address[2],
                address[3], address[4], address[5]));
    }
    public BluetoothLeScanner getBluetoothLeScanner() { return null; }
    public boolean isMultipleAdvertisementSupported() { return false; }
    public boolean isOffloadedFilteringSupported() { return false; }
    public boolean isOffloadedScanBatchingSupported() { return false; }
    public boolean isLe2MPhySupported() { return false; }
    public boolean isLeCodedPhySupported() { return false; }
    public boolean isLeExtendedAdvertisingSupported() { return false; }
    public boolean isLePeriodicAdvertisingSupported() { return false; }
    public int getLeMaximumAdvertisingDataLength() { return 0; }
    public int getProfileConnectionState(int profile) { return STATE_DISCONNECTED; }

    public boolean getProfileProxy(android.content.Context context, BluetoothProfile.ServiceListener listener,
            int profile) {
        return false;
    }

    public void closeProfileProxy(int profile, BluetoothProfile proxy) {}

    @Deprecated
    public boolean startLeScan(LeScanCallback callback) { return false; }
    @Deprecated
    public boolean startLeScan(UUID[] serviceUuids, LeScanCallback callback) { return false; }
    @Deprecated
    public void stopLeScan(LeScanCallback callback) {}

    /** The old LE scan callback. */
    public interface LeScanCallback {
        void onLeScan(BluetoothDevice device, int rssi, byte[] scanRecord);
    }
}
