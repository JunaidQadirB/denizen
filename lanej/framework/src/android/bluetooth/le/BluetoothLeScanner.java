package android.bluetooth.le;

import java.util.List;

/**
 * Scans for BLE devices. There is no adapter here, so BluetoothAdapter never hands one out; a
 * scan started anyway fails at once with SCAN_FAILED_FEATURE_UNSUPPORTED.
 */
public final class BluetoothLeScanner {
    private BluetoothLeScanner() {}

    public void startScan(ScanCallback callback) {
        callback.onScanFailed(ScanCallback.SCAN_FAILED_FEATURE_UNSUPPORTED);
    }

    public void startScan(List<ScanFilter> filters, ScanSettings settings, ScanCallback callback) {
        callback.onScanFailed(ScanCallback.SCAN_FAILED_FEATURE_UNSUPPORTED);
    }

    public void stopScan(ScanCallback callback) {}
    public void flushPendingScanResults(ScanCallback callback) {}
}
