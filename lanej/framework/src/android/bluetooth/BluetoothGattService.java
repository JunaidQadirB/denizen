package android.bluetooth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A GATT service: a UUID, a type and its characteristics. */
public class BluetoothGattService {
    public static final int SERVICE_TYPE_PRIMARY = 0;
    public static final int SERVICE_TYPE_SECONDARY = 1;

    private final UUID mUuid;
    private final int mServiceType;
    private final List<BluetoothGattCharacteristic> mCharacteristics = new ArrayList<>();
    private final List<BluetoothGattService> mIncluded = new ArrayList<>();

    public BluetoothGattService(UUID uuid, int serviceType) {
        mUuid = uuid;
        mServiceType = serviceType;
    }

    public UUID getUuid() { return mUuid; }
    public int getType() { return mServiceType; }
    public int getInstanceId() { return 0; }
    public List<BluetoothGattCharacteristic> getCharacteristics() { return mCharacteristics; }
    public List<BluetoothGattService> getIncludedServices() { return mIncluded; }

    public boolean addCharacteristic(BluetoothGattCharacteristic characteristic) {
        mCharacteristics.add(characteristic);
        characteristic.setService(this);
        return true;
    }

    public boolean addService(BluetoothGattService service) {
        mIncluded.add(service);
        return true;
    }

    public BluetoothGattCharacteristic getCharacteristic(UUID uuid) {
        for (BluetoothGattCharacteristic c : mCharacteristics) {
            if (c.getUuid().equals(uuid)) return c;
        }
        return null;
    }
}
