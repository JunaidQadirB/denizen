package android.hardware.usb;

/** An endpoint of a USB interface. None exist here. */
public class UsbEndpoint {
    private UsbEndpoint() {}

    public int getAddress() { return 0; }
    public int getEndpointNumber() { return 0; }
    public int getDirection() { return 0; }
    public int getType() { return 0; }
    public int getMaxPacketSize() { return 0; }
    public int getInterval() { return 0; }
}
