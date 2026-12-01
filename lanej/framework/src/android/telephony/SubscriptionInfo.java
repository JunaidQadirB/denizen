package android.telephony;

/** A SIM subscription's details. None exist here; the type is for apps that read them. */
public class SubscriptionInfo implements android.os.Parcelable {
    private SubscriptionInfo() {}

    public int getSubscriptionId() { return SubscriptionManager.INVALID_SUBSCRIPTION_ID; }
    public String getIccId() { return ""; }
    public int getSimSlotIndex() { return SubscriptionManager.INVALID_SIM_SLOT_INDEX; }
    public CharSequence getDisplayName() { return ""; }
    public CharSequence getCarrierName() { return ""; }
    public int getDataRoaming() { return 0; }
    public String getNumber() { return ""; }
    public int getMcc() { return 0; }
    public int getMnc() { return 0; }
    public String getMccString() { return null; }
    public String getMncString() { return null; }
    public String getCountryIso() { return ""; }
    public boolean isEmbedded() { return false; }
    public boolean isOpportunistic() { return false; }
    public int getCarrierId() { return TelephonyManager.UNKNOWN_CARRIER_ID; }
    public int getIconTint() { return 0; }
    public android.graphics.Bitmap createIconBitmap(android.content.Context context) { return null; }

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) {}

    public static final Creator<SubscriptionInfo> CREATOR = new Creator<SubscriptionInfo>() {
        @Override public SubscriptionInfo createFromParcel(android.os.Parcel in) { return new SubscriptionInfo(); }
        @Override public SubscriptionInfo[] newArray(int size) { return new SubscriptionInfo[size]; }
    };
}
