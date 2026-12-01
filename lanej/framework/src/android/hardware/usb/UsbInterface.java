package android.hardware.usb;

/** An interface of a USB device. None exist here. */
public class UsbInterface {
    private UsbInterface() {}

    public int getId() { return 0; }
    public int getInterfaceClass() { return 0; }
    public int getInterfaceSubclass() { return 0; }
    public int getInterfaceProtocol() { return 0; }
    public int getEndpointCount() { return 0; }
    public UsbEndpoint getEndpoint(int index) { throw new ArrayIndexOutOfBoundsException(index); }
}
