package android.bluetooth.le;

import android.os.ParcelUuid;

/** What a BLE scan matches: name, address, service UUID, service or manufacturer data. */
public final class ScanFilter {
    private final String mDeviceName;
    private final String mDeviceAddress;
    private final ParcelUuid mServiceUuid;
    private final int mManufacturerId;
    private final byte[] mManufacturerData;

    private ScanFilter(Builder b) {
        mDeviceName = b.mDeviceName;
        mDeviceAddress = b.mDeviceAddress;
        mServiceUuid = b.mServiceUuid;
        mManufacturerId = b.mManufacturerId;
        mManufacturerData = b.mManufacturerData;
    }

    public String getDeviceName() { return mDeviceName; }
    public String getDeviceAddress() { return mDeviceAddress; }
    public ParcelUuid getServiceUuid() { return mServiceUuid; }
    public int getManufacturerId() { return mManufacturerId; }
    public byte[] getManufacturerData() { return mManufacturerData; }

    /** Builds a ScanFilter. */
    public static final class Builder {
        private String mDeviceName;
        private String mDeviceAddress;
        private ParcelUuid mServiceUuid;
        private int mManufacturerId = -1;
        private byte[] mManufacturerData;

        public Builder() {}

        public Builder setDeviceName(String deviceName) { mDeviceName = deviceName; return this; }
        public Builder setDeviceAddress(String deviceAddress) { mDeviceAddress = deviceAddress; return this; }
        public Builder setServiceUuid(ParcelUuid serviceUuid) { mServiceUuid = serviceUuid; return this; }
        public Builder setServiceUuid(ParcelUuid serviceUuid, ParcelUuid uuidMask) { mServiceUuid = serviceUuid; return this; }
        public Builder setServiceData(ParcelUuid serviceDataUuid, byte[] serviceData) { return this; }
        public Builder setServiceData(ParcelUuid serviceDataUuid, byte[] serviceData, byte[] serviceDataMask) { return this; }

        public Builder setManufacturerData(int manufacturerId, byte[] manufacturerData) {
            mManufacturerId = manufacturerId;
            mManufacturerData = manufacturerData;
            return this;
        }

        public Builder setManufacturerData(int manufacturerId, byte[] manufacturerData, byte[] manufacturerDataMask) {
            return setManufacturerData(manufacturerId, manufacturerData);
        }

        public ScanFilter build() { return new ScanFilter(this); }
    }
}
