package android.hardware.usb;

import android.app.PendingIntent;
import java.util.HashMap;

/**
 * USB host and accessory access. Apps are not given the Mac's USB devices, so this answers as a
 * device with nothing plugged in: no devices, no accessories, no permission to grant.
 */
public class UsbManager {
    public static final String ACTION_USB_DEVICE_ATTACHED = "android.hardware.usb.action.USB_DEVICE_ATTACHED";
    public static final String ACTION_USB_DEVICE_DETACHED = "android.hardware.usb.action.USB_DEVICE_DETACHED";
    public static final String ACTION_USB_ACCESSORY_ATTACHED = "android.hardware.usb.action.USB_ACCESSORY_ATTACHED";
    public static final String ACTION_USB_ACCESSORY_DETACHED = "android.hardware.usb.action.USB_ACCESSORY_DETACHED";
    public static final String EXTRA_DEVICE = "device";
    public static final String EXTRA_ACCESSORY = "accessory";
    public static final String EXTRA_PERMISSION_GRANTED = "permission";

    /** @hide Created by ContextImpl. */
    public UsbManager() {}

    public HashMap<String, UsbDevice> getDeviceList() { return new HashMap<>(); }
    public UsbAccessory[] getAccessoryList() { return null; }
    public UsbDeviceConnection openDevice(UsbDevice device) { return null; }
    public android.os.ParcelFileDescriptor openAccessory(UsbAccessory accessory) { return null; }
    public boolean hasPermission(UsbDevice device) { return false; }
    public boolean hasPermission(UsbAccessory accessory) { return false; }

    /** There is no device to ask about; the request is dropped. */
    public void requestPermission(UsbDevice device, PendingIntent pi) {}
    public void requestPermission(UsbAccessory accessory, PendingIntent pi) {}

}
