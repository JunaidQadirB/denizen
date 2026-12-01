package android.speech.tts;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** A voice: its name (here the Mac voice's identifier), locale, quality and latency. */
public class Voice implements Parcelable {
    public static final int QUALITY_VERY_LOW = 100;
    public static final int QUALITY_LOW = 200;
    public static final int QUALITY_NORMAL = 300;
    public static final int QUALITY_HIGH = 400;
    public static final int QUALITY_VERY_HIGH = 500;
    public static final int LATENCY_VERY_LOW = 100;
    public static final int LATENCY_LOW = 200;
    public static final int LATENCY_NORMAL = 300;
    public static final int LATENCY_HIGH = 400;
    public static final int LATENCY_VERY_HIGH = 500;

    private final String mName;
    private final Locale mLocale;
    private final int mQuality;
    private final int mLatency;
    private final boolean mRequiresNetworkConnection;
    private final Set<String> mFeatures;

    public Voice(String name, Locale locale, int quality, int latency, boolean requiresNetworkConnection,
            Set<String> features) {
        mName = name;
        mLocale = locale;
        mQuality = quality;
        mLatency = latency;
        mRequiresNetworkConnection = requiresNetworkConnection;
        mFeatures = features == null ? new HashSet<>() : new HashSet<>(features);
    }

    public String getName() { return mName; }
    public Locale getLocale() { return mLocale; }
    public int getQuality() { return mQuality; }
    public int getLatency() { return mLatency; }
    public boolean isNetworkConnectionRequired() { return mRequiresNetworkConnection; }
    public Set<String> getFeatures() { return Collections.unmodifiableSet(mFeatures); }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Voice)) return false;
        Voice v = (Voice) o;
        return mName.equals(v.mName) && mLocale.equals(v.mLocale) && mQuality == v.mQuality && mLatency == v.mLatency
                && mRequiresNetworkConnection == v.mRequiresNetworkConnection && mFeatures.equals(v.mFeatures);
    }

    @Override
    public int hashCode() { return mName.hashCode() * 31 + mLocale.hashCode(); }

    @Override
    public String toString() {
        return "Voice[Name: " + mName + ", locale: " + mLocale + ", quality: " + mQuality + ", latency: " + mLatency
                + ", requiresNetwork: " + mRequiresNetworkConnection + ", features: " + mFeatures + "]";
    }

    @Override public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mName);
        dest.writeString(mLocale.toLanguageTag());
        dest.writeInt(mQuality);
        dest.writeInt(mLatency);
        dest.writeInt(mRequiresNetworkConnection ? 1 : 0);
        dest.writeStringArray(mFeatures.toArray(new String[0]));
    }

    public static final Creator<Voice> CREATOR = new Creator<Voice>() {
        @Override
        public Voice createFromParcel(Parcel in) {
            String name = in.readString();
            Locale locale = Locale.forLanguageTag(in.readString());
            int quality = in.readInt();
            int latency = in.readInt();
            boolean network = in.readInt() != 0;
            String[] features = in.createStringArray();
            Set<String> set = new HashSet<>();
            if (features != null) Collections.addAll(set, features);
            return new Voice(name, locale, quality, latency, network, set);
        }

        @Override public Voice[] newArray(int size) { return new Voice[size]; }
    };
}
