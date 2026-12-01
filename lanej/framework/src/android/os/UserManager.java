package android.os;

/** The user service: one user, unlocked, with no restrictions. */
public class UserManager {
    /** @hide */
    public UserManager() {}

    public boolean isUserUnlocked() { return true; }
    public boolean isUserUnlocked(UserHandle user) { return true; }
    public boolean isSystemUser() { return true; }
    public boolean isManagedProfile() { return false; }
    public boolean isDemoUser() { return false; }
    public boolean isUserAGoat() { return false; }
    /** There are no work profiles, so none is in quiet mode. */
    public boolean isQuietModeEnabled(UserHandle userHandle) { return false; }
    public boolean requestQuietModeEnabled(boolean enableQuietMode, UserHandle userHandle) { return false; }
    public boolean hasUserRestriction(String restrictionKey) { return false; }
    public Bundle getUserRestrictions() { return new Bundle(); }
    public Bundle getApplicationRestrictions(String packageName) { return new Bundle(); }
    public long getSerialNumberForUser(UserHandle user) { return 0; }
    public java.util.List<UserHandle> getUserProfiles() { return java.util.Collections.singletonList(UserHandle.OWNER); }
    public static boolean supportsMultipleUsers() { return false; }
}
