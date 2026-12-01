package android.app.admin;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;

/**
 * The receiver a device-admin app declares. No admin is ever enabled here, so the system never
 * sends it the admin broadcasts; a broadcast sent to it by the app itself is dispatched to the
 * matching callback, as on Android.
 */
public class DeviceAdminReceiver extends BroadcastReceiver {
    public static final String ACTION_DEVICE_ADMIN_ENABLED = "android.app.action.DEVICE_ADMIN_ENABLED";
    public static final String ACTION_DEVICE_ADMIN_DISABLE_REQUESTED = "android.app.action.DEVICE_ADMIN_DISABLE_REQUESTED";
    public static final String ACTION_DEVICE_ADMIN_DISABLED = "android.app.action.DEVICE_ADMIN_DISABLED";
    public static final String ACTION_PASSWORD_CHANGED = "android.app.action.ACTION_PASSWORD_CHANGED";
    public static final String ACTION_PASSWORD_FAILED = "android.app.action.ACTION_PASSWORD_FAILED";
    public static final String ACTION_PASSWORD_SUCCEEDED = "android.app.action.ACTION_PASSWORD_SUCCEEDED";
    public static final String ACTION_PASSWORD_EXPIRING = "android.app.action.ACTION_PASSWORD_EXPIRING";
    public static final String EXTRA_DISABLE_WARNING = "android.app.extra.DISABLE_WARNING";
    public static final String DEVICE_ADMIN_META_DATA = "android.app.device_admin";

    private DevicePolicyManager mManager;
    private ComponentName mWho;

    public DeviceAdminReceiver() {}

    public DevicePolicyManager getManager(Context context) {
        if (mManager == null) mManager = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
        return mManager;
    }

    public ComponentName getWho(Context context) {
        if (mWho == null) mWho = new ComponentName(context, getClass());
        return mWho;
    }

    public void onEnabled(Context context, Intent intent) {}
    public CharSequence onDisableRequested(Context context, Intent intent) { return null; }
    public void onDisabled(Context context, Intent intent) {}
    @Deprecated public void onPasswordChanged(Context context, Intent intent) {}
    public void onPasswordChanged(Context context, Intent intent, UserHandle user) { onPasswordChanged(context, intent); }
    @Deprecated public void onPasswordFailed(Context context, Intent intent) {}
    public void onPasswordFailed(Context context, Intent intent, UserHandle user) { onPasswordFailed(context, intent); }
    @Deprecated public void onPasswordSucceeded(Context context, Intent intent) {}
    public void onPasswordSucceeded(Context context, Intent intent, UserHandle user) { onPasswordSucceeded(context, intent); }
    @Deprecated public void onPasswordExpiring(Context context, Intent intent) {}
    public void onPasswordExpiring(Context context, Intent intent, UserHandle user) { onPasswordExpiring(context, intent); }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        UserHandle user = android.os.Process.myUserHandle();
        if (ACTION_DEVICE_ADMIN_ENABLED.equals(action)) {
            onEnabled(context, intent);
        } else if (ACTION_DEVICE_ADMIN_DISABLE_REQUESTED.equals(action)) {
            onDisableRequested(context, intent);  // no system settings screen shows the warning
        } else if (ACTION_DEVICE_ADMIN_DISABLED.equals(action)) {
            onDisabled(context, intent);
        } else if (ACTION_PASSWORD_CHANGED.equals(action)) {
            onPasswordChanged(context, intent, user);
        } else if (ACTION_PASSWORD_FAILED.equals(action)) {
            onPasswordFailed(context, intent, user);
        } else if (ACTION_PASSWORD_SUCCEEDED.equals(action)) {
            onPasswordSucceeded(context, intent, user);
        } else if (ACTION_PASSWORD_EXPIRING.equals(action)) {
            onPasswordExpiring(context, intent, user);
        }
    }
}
