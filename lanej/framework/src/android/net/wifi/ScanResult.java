package android.net.wifi;

import android.os.Parcel;
import android.os.Parcelable;

/** One access point a Wi-Fi scan found. Scans here find none; the type is for apps' own use. */
public class ScanResult implements Parcelable {
    public static final int CHANNEL_WIDTH_20MHZ = 0;
    public static final int CHANNEL_WIDTH_40MHZ = 1;
    public static final int CHANNEL_WIDTH_80MHZ = 2;
    public static final int CHANNEL_WIDTH_160MHZ = 3;
    public static final int CHANNEL_WIDTH_80MHZ_PLUS_MHZ = 4;
    public static final int WIFI_STANDARD_UNKNOWN = 0;
    public static final int WIFI_STANDARD_LEGACY = 1;
    public static final int WIFI_STANDARD_11N = 4;
    public static final int WIFI_STANDARD_11AC = 5;
    public static final int WIFI_STANDARD_11AX = 6;
    public static final int WIFI_STANDARD_11BE = 8;
    public static final long UNSPECIFIED = -1;

    public String SSID;
    public String BSSID;
    public String capabilities;
    public int level;
    public int frequency;
    public int centerFreq0;
    public int centerFreq1;
    public int channelWidth;
    public long timestamp;
    public CharSequence operatorFriendlyName;
    public CharSequence venueName;

    public ScanResult() {}

    public ScanResult(ScanResult source) {
        if (source == null) return;
        SSID = source.SSID;
        BSSID = source.BSSID;
        capabilities = source.capabilities;
        level = source.level;
        frequency = source.frequency;
        centerFreq0 = source.centerFreq0;
        centerFreq1 = source.centerFreq1;
        channelWidth = source.channelWidth;
        timestamp = source.timestamp;
        operatorFriendlyName = source.operatorFriendlyName;
        venueName = source.venueName;
    }

    public boolean is80211mcResponder() { return false; }
    public boolean isPasspointNetwork() { return false; }
    public int getWifiStandard() { return WIFI_STANDARD_UNKNOWN; }

    @Override
    public String toString() {
        return "SSID: " + SSID + ", BSSID: " + BSSID + ", capabilities: " + capabilities + ", level: " + level
                + ", frequency: " + frequency + ", timestamp: " + timestamp;
    }

    @Override public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(SSID);
        dest.writeString(BSSID);
        dest.writeString(capabilities);
        dest.writeInt(level);
        dest.writeInt(frequency);
        dest.writeLong(timestamp);
    }

    public static final Creator<ScanResult> CREATOR = new Creator<ScanResult>() {
        @Override
        public ScanResult createFromParcel(Parcel in) {
            ScanResult r = new ScanResult();
            r.SSID = in.readString();
            r.BSSID = in.readString();
            r.capabilities = in.readString();
            r.level = in.readInt();
            r.frequency = in.readInt();
            r.timestamp = in.readLong();
            return r;
        }

        @Override public ScanResult[] newArray(int size) { return new ScanResult[size]; }
    };
}
