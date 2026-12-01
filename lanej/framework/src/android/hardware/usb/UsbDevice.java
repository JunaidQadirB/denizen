package android.hardware.usb;

import android.os.Parcel;
import android.os.Parcelable;

/** A USB device attached to the host. None are ever reported here; the type is for apps' code. */
public class UsbDevice implements Parcelable {
    private final String mName;
    private final int mVendorId;
    private final int mProductId;

    private UsbDevice(String name, int vendorId, int productId) {
        mName = name;
        mVendorId = vendorId;
        mProductId = productId;
    }

    public String getDeviceName() { return mName; }
    public int getDeviceId() { return 0; }
    public int getVendorId() { return mVendorId; }
    public int getProductId() { return mProductId; }
    public int getDeviceClass() { return 0; }
    public int getDeviceSubclass() { return 0; }
    public int getDeviceProtocol() { return 0; }
    public String getManufacturerName() { return null; }
    public String getProductName() { return null; }
    public String getVersion() { return ""; }
    public String getSerialNumber() { return null; }
    public int getConfigurationCount() { return 0; }
    public int getInterfaceCount() { return 0; }

    public UsbInterface getInterface(int index) { throw new ArrayIndexOutOfBoundsException(index); }

    public static int getDeviceId(String name) { return 0; }
    public static String getDeviceName(int id) { return null; }

    @Override public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mName);
        dest.writeInt(mVendorId);
        dest.writeInt(mProductId);
    }

    public static final Creator<UsbDevice> CREATOR = new Creator<UsbDevice>() {
        @Override public UsbDevice createFromParcel(Parcel in) { return new UsbDevice(in.readString(), in.readInt(), in.readInt()); }
        @Override public UsbDevice[] newArray(int size) { return new UsbDevice[size]; }
    };
}
