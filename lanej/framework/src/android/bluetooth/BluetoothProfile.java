package android.bluetooth;

import java.util.List;

/** A Bluetooth profile proxy's interface and the profile and connection-state constants. */
public interface BluetoothProfile {
    String EXTRA_STATE = "android.bluetooth.profile.extra.STATE";
    String EXTRA_PREVIOUS_STATE = "android.bluetooth.profile.extra.PREVIOUS_STATE";
    int STATE_DISCONNECTED = 0;
    int STATE_CONNECTING = 1;
    int STATE_CONNECTED = 2;
    int STATE_DISCONNECTING = 3;
    int HEADSET = 1;
    int A2DP = 2;
    int HEALTH = 3;
    int HID_DEVICE = 19;
    int SAP = 10;
    int GATT = 7;
    int GATT_SERVER = 8;
    int HEARING_AID = 21;
    int LE_AUDIO = 22;

    List<BluetoothDevice> getConnectedDevices();
    List<BluetoothDevice> getDevicesMatchingConnectionStates(int[] states);
    int getConnectionState(BluetoothDevice device);

    /** Told when a profile proxy connects or disconnects. */
    interface ServiceListener {
        void onServiceConnected(int profile, BluetoothProfile proxy);
        void onServiceDisconnected(int profile);
    }
}
