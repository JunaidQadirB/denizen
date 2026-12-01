package android.content;

import android.os.Bundle;
import android.os.PersistableBundle;

/**
 * Restrictions an enterprise administrator sets on an app. No administrator manages apps here,
 * so there are none: an empty bundle and no restrictions provider, as on an unmanaged device.
 */
public class RestrictionsManager {
    public static final String ACTION_PERMISSION_RESPONSE_RECEIVED = "android.content.action.PERMISSION_RESPONSE_RECEIVED";
    public static final String ACTION_REQUEST_PERMISSION = "android.content.action.REQUEST_PERMISSION";
    public static final String ACTION_REQUEST_LOCAL_APPROVAL = "android.content.action.REQUEST_LOCAL_APPROVAL";
    public static final String EXTRA_RESPONSE_BUNDLE = "android.content.extra.RESPONSE_BUNDLE";
    public static final String EXTRA_REQUEST_TYPE = "android.request.type";
    public static final String EXTRA_REQUEST_ID = "android.request.id";
    public static final String EXTRA_REQUEST_BUNDLE = "android.request.bundle";
    public static final String REQUEST_TYPE_APPROVAL = "android.request.type.approval";
    public static final String REQUEST_KEY_ID = "android.request.id";
    public static final String REQUEST_KEY_DATA = "android.request.data";
    public static final String REQUEST_KEY_TITLE = "android.request.title";
    public static final String REQUEST_KEY_MESSAGE = "android.request.mesg";
    public static final String REQUEST_KEY_ICON = "android.request.icon";
    public static final String REQUEST_KEY_APPROVE_LABEL = "android.request.approve_label";
    public static final String REQUEST_KEY_DENY_LABEL = "android.request.deny_label";
    public static final String REQUEST_KEY_NEW_REQUEST = "android.request.new_request";
    public static final String RESPONSE_KEY_RESULT = "android.response.result";
    public static final int RESULT_APPROVED = 1;
    public static final int RESULT_DENIED = 2;
    public static final int RESULT_NO_RESPONSE = 3;
    public static final int RESULT_UNKNOWN_REQUEST = 4;
    public static final int RESULT_ERROR = 5;

    /** @hide */
    public RestrictionsManager() {}

    public Bundle getApplicationRestrictions() { return new Bundle(); }
    public boolean hasRestrictionsProvider() { return false; }

    /** As Android with no restrictions provider. */
    public void requestPermission(String requestType, String requestId, PersistableBundle request) {
        throw new IllegalStateException("Cannot request permission without a restrictions provider registered");
    }

    public Intent createLocalApprovalIntent() { return null; }

    public void notifyPermissionResponse(String packageName, PersistableBundle response) {}
}
