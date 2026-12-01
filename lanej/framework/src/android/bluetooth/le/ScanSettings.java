package android.bluetooth.le;

/** How a BLE scan runs: mode, callback type, match settings and report delay. */
public final class ScanSettings {
    public static final int SCAN_MODE_OPPORTUNISTIC = -1;
    public static final int SCAN_MODE_LOW_POWER = 0;
    public static final int SCAN_MODE_BALANCED = 1;
    public static final int SCAN_MODE_LOW_LATENCY = 2;
    public static final int CALLBACK_TYPE_ALL_MATCHES = 1;
    public static final int CALLBACK_TYPE_FIRST_MATCH = 2;
    public static final int CALLBACK_TYPE_MATCH_LOST = 4;
    public static final int MATCH_MODE_AGGRESSIVE = 1;
    public static final int MATCH_MODE_STICKY = 2;
    public static final int MATCH_NUM_ONE_ADVERTISEMENT = 1;
    public static final int MATCH_NUM_FEW_ADVERTISEMENT = 2;
    public static final int MATCH_NUM_MAX_ADVERTISEMENT = 3;
    public static final int PHY_LE_ALL_SUPPORTED = 255;

    private final int mScanMode;
    private final int mCallbackType;
    private final long mReportDelayMillis;
    private final boolean mLegacy;
    private final int mPhy;

    private ScanSettings(int scanMode, int callbackType, long reportDelayMillis, boolean legacy, int phy) {
        mScanMode = scanMode;
        mCallbackType = callbackType;
        mReportDelayMillis = reportDelayMillis;
        mLegacy = legacy;
        mPhy = phy;
    }

    public int getScanMode() { return mScanMode; }
    public int getCallbackType() { return mCallbackType; }
    public long getReportDelayMillis() { return mReportDelayMillis; }
    public boolean getLegacy() { return mLegacy; }
    public int getPhy() { return mPhy; }

    /** Builds ScanSettings. */
    public static final class Builder {
        private int mScanMode = SCAN_MODE_LOW_POWER;
        private int mCallbackType = CALLBACK_TYPE_ALL_MATCHES;
        private long mReportDelayMillis;
        private boolean mLegacy = true;
        private int mPhy = PHY_LE_ALL_SUPPORTED;

        public Builder() {}

        public Builder setScanMode(int scanMode) { mScanMode = scanMode; return this; }
        public Builder setCallbackType(int callbackType) { mCallbackType = callbackType; return this; }
        public Builder setReportDelay(long reportDelayMillis) { mReportDelayMillis = reportDelayMillis; return this; }
        public Builder setNumOfMatches(int numOfMatches) { return this; }
        public Builder setMatchMode(int matchMode) { return this; }
        public Builder setLegacy(boolean legacy) { mLegacy = legacy; return this; }
        public Builder setPhy(int phy) { mPhy = phy; return this; }

        public ScanSettings build() {
            return new ScanSettings(mScanMode, mCallbackType, mReportDelayMillis, mLegacy, mPhy);
        }
    }
}
