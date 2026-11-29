package android.os;

/** A user on the device; there is one. */
public final class UserHandle {
    public static final UserHandle OWNER = new UserHandle(0);
    private final int mHandle;

    private UserHandle(int h) {
        mHandle = h;
    }

    public static UserHandle getUserHandleForUid(int uid) { return OWNER; }
    public int hashCode() { return mHandle; }
    public boolean equals(Object o) { return o instanceof UserHandle && ((UserHandle) o).mHandle == mHandle; }
}
