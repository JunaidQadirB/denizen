package android.telephony;

import android.content.Context;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

/** SIM subscriptions: none, as on a device with no SIM slot. */
public class SubscriptionManager {
    public static final int INVALID_SUBSCRIPTION_ID = -1;
    public static final int DEFAULT_SUBSCRIPTION_ID = Integer.MAX_VALUE;
    public static final int INVALID_SIM_SLOT_INDEX = -1;
    public static final String ACTION_DEFAULT_SUBSCRIPTION_CHANGED = "android.telephony.action.DEFAULT_SUBSCRIPTION_CHANGED";
    public static final String ACTION_DEFAULT_SMS_SUBSCRIPTION_CHANGED = "android.telephony.action.DEFAULT_SMS_SUBSCRIPTION_CHANGED";
    public static final String EXTRA_SUBSCRIPTION_INDEX = "android.telephony.extra.SUBSCRIPTION_INDEX";
    public static final String EXTRA_SLOT_INDEX = "android.telephony.extra.SLOT_INDEX";

    /** @hide Created by ContextImpl. */
    public SubscriptionManager() {}

    public static SubscriptionManager from(Context context) {
        return (SubscriptionManager) context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);
    }

    public static int getDefaultSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getDefaultDataSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getDefaultSmsSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getDefaultVoiceSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getActiveDataSubscriptionId() { return INVALID_SUBSCRIPTION_ID; }
    public static int getSlotIndex(int subscriptionId) { return INVALID_SIM_SLOT_INDEX; }
    public static int getSubscriptionId(int slotIndex) { return INVALID_SUBSCRIPTION_ID; }
    public static boolean isValidSubscriptionId(int subscriptionId) { return subscriptionId > INVALID_SUBSCRIPTION_ID; }
    public static boolean isUsableSubscriptionId(int subscriptionId) { return false; }

    public List<SubscriptionInfo> getActiveSubscriptionInfoList() { return null; }
    public List<SubscriptionInfo> getCompleteActiveSubscriptionInfoList() { return Collections.emptyList(); }
    public List<SubscriptionInfo> getAccessibleSubscriptionInfoList() { return null; }
    public List<SubscriptionInfo> getOpportunisticSubscriptions() { return Collections.emptyList(); }
    public List<SubscriptionInfo> getSubscriptionsInGroup(android.os.ParcelUuid groupUuid) { return Collections.emptyList(); }
    public SubscriptionInfo getActiveSubscriptionInfo(int subId) { return null; }
    public SubscriptionInfo getActiveSubscriptionInfoForSimSlotIndex(int slotIndex) { return null; }
    public int getActiveSubscriptionInfoCount() { return 0; }
    public int getActiveSubscriptionInfoCountMax() { return 0; }
    public int[] getActiveSubscriptionIdList() { return new int[0]; }
    public boolean isNetworkRoaming(int subId) { return false; }
    public boolean isActiveSubscriptionId(int subscriptionId) { return false; }
    public String getPhoneNumber(int subscriptionId) { return ""; }
    public boolean canManageSubscription(SubscriptionInfo info) { return false; }

    /** Nothing ever changes, so a listener is kept but only told once, as Android does on add. */
    public void addOnSubscriptionsChangedListener(OnSubscriptionsChangedListener listener) {
        if (listener != null) {
            new android.os.Handler(android.os.Looper.getMainLooper()).post(listener::onSubscriptionsChanged);
        }
    }

    public void addOnSubscriptionsChangedListener(Executor executor, OnSubscriptionsChangedListener listener) {
        if (listener != null) executor.execute(listener::onSubscriptionsChanged);
    }

    public void removeOnSubscriptionsChangedListener(OnSubscriptionsChangedListener listener) {}
    public void addOnOpportunisticSubscriptionsChangedListener(Executor executor, OnOpportunisticSubscriptionsChangedListener listener) {}
    public void removeOnOpportunisticSubscriptionsChangedListener(OnOpportunisticSubscriptionsChangedListener listener) {}

    public static class OnSubscriptionsChangedListener {
        public OnSubscriptionsChangedListener() {}
        public void onSubscriptionsChanged() {}
    }

    public static class OnOpportunisticSubscriptionsChangedListener {
        public OnOpportunisticSubscriptionsChangedListener() {}
        public void onOpportunisticSubscriptionsChanged() {}
    }
}
