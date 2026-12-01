package android.hardware.usb;

/** An open USB device. UsbManager never opens one here, so no instance is ever handed out. */
public class UsbDeviceConnection {
    private UsbDeviceConnection() {}

    public int getFileDescriptor() { return -1; }
    public byte[] getRawDescriptors() { return null; }
    public boolean claimInterface(UsbInterface intf, boolean force) { return false; }
    public boolean releaseInterface(UsbInterface intf) { return false; }
    public int controlTransfer(int requestType, int request, int value, int index, byte[] buffer, int length, int timeout) { return -1; }
    public int bulkTransfer(UsbEndpoint endpoint, byte[] buffer, int length, int timeout) { return -1; }
    public String getSerial() { return null; }
    public void close() {}
}
