package android.bluetooth.le;

import android.os.ParcelUuid;
import android.util.SparseArray;
import java.util.List;
import java.util.Map;

/** A BLE advertisement's contents. No scan produces one here; it is kept for apps' types. */
public final class ScanRecord {
    private final byte[] mBytes;

    private ScanRecord(byte[] bytes) {
        mBytes = bytes;
    }

    public byte[] getBytes() { return mBytes; }
    public int getAdvertiseFlags() { return -1; }
    public List<ParcelUuid> getServiceUuids() { return null; }
    public List<ParcelUuid> getServiceSolicitationUuids() { return null; }
    public SparseArray<byte[]> getManufacturerSpecificData() { return new SparseArray<>(); }
    public byte[] getManufacturerSpecificData(int manufacturerId) { return null; }
    public Map<ParcelUuid, byte[]> getServiceData() { return new java.util.HashMap<>(); }
    public byte[] getServiceData(ParcelUuid serviceDataUuid) { return null; }
    public int getTxPowerLevel() { return Integer.MIN_VALUE; }
    public String getDeviceName() { return null; }
}
