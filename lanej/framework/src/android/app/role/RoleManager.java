package android.app.role;

import android.content.Intent;

/** Default-app roles (browser, SMS...). The Mac's default apps are not Android roles: none are available. */
public final class RoleManager {
    public static final String ROLE_BROWSER = "android.app.role.BROWSER";
    public static final String ROLE_HOME = "android.app.role.HOME";
    public static final String ROLE_SMS = "android.app.role.SMS";
    public static final String ROLE_DIALER = "android.app.role.DIALER";
    public static final String ROLE_ASSISTANT = "android.app.role.ASSISTANT";

    /** @hide */
    public RoleManager() {}

    public boolean isRoleAvailable(String roleName) { return false; }
    public boolean isRoleHeld(String roleName) { return false; }

    /** An intent nothing answers here; an app checks isRoleAvailable first. */
    public Intent createRequestRoleIntent(String roleName) {
        return new Intent("android.app.role.action.REQUEST_ROLE").putExtra("android.app.role.extra.ROLE_NAME", roleName);
    }
}
