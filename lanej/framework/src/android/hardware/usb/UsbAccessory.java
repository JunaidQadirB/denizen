package android.hardware.usb;

import android.os.Parcel;
import android.os.Parcelable;

/** A USB accessory. None are ever attached here; the type is for apps' code. */
public class UsbAccessory implements Parcelable {
    private UsbAccessory() {}

    public String getManufacturer() { return null; }
    public String getModel() { return null; }
    public String getDescription() { return null; }
    public String getVersion() { return null; }
    public String getUri() { return null; }
    public String getSerial() { return null; }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) {}

    public static final Creator<UsbAccessory> CREATOR = new Creator<UsbAccessory>() {
        @Override public UsbAccessory createFromParcel(Parcel in) { return new UsbAccessory(); }
        @Override public UsbAccessory[] newArray(int size) { return new UsbAccessory[size]; }
    };
}
