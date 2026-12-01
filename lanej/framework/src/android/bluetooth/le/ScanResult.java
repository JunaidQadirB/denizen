package android.bluetooth.le;

import android.bluetooth.BluetoothDevice;

/** One BLE advertisement seen by a scan: the device, its record, RSSI and time. */
public final class ScanResult {
    public static final int DATA_COMPLETE = 0;
    public static final int DATA_TRUNCATED = 2;
    public static final int PHY_UNUSED = 0;
    public static final int SID_NOT_PRESENT = 0xFF;
    public static final int TX_POWER_NOT_PRESENT = 127;
    public static final int PERIODIC_INTERVAL_NOT_PRESENT = 0;

    private final BluetoothDevice mDevice;
    private final ScanRecord mScanRecord;
    private final int mRssi;
    private final long mTimestampNanos;

    @Deprecated
    public ScanResult(BluetoothDevice device, ScanRecord scanRecord, int rssi, long timestampNanos) {
        mDevice = device;
        mScanRecord = scanRecord;
        mRssi = rssi;
        mTimestampNanos = timestampNanos;
    }

    public BluetoothDevice getDevice() { return mDevice; }
    public ScanRecord getScanRecord() { return mScanRecord; }
    public int getRssi() { return mRssi; }
    public long getTimestampNanos() { return mTimestampNanos; }
    public boolean isLegacy() { return true; }
    public boolean isConnectable() { return true; }
    public int getDataStatus() { return DATA_COMPLETE; }
    public int getPrimaryPhy() { return android.bluetooth.BluetoothDevice.PHY_LE_1M; }
    public int getSecondaryPhy() { return PHY_UNUSED; }
    public int getAdvertisingSid() { return SID_NOT_PRESENT; }
    public int getTxPower() { return TX_POWER_NOT_PRESENT; }
    public int getPeriodicAdvertisingInterval() { return PERIODIC_INTERVAL_NOT_PRESENT; }
}
