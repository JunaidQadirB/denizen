package android.media.session;

import android.content.ComponentName;
import android.os.Handler;
import java.util.Collections;
import java.util.List;

/**
 * The system's list of media sessions. Listing other apps' sessions needs a notification
 * listener, which is never bound here, so Android's SecurityException is what callers get; with
 * the component they would see no other sessions, as there are no other apps.
 */
public final class MediaSessionManager {
    /** @hide Created by ContextImpl. */
    public MediaSessionManager() {}

    public List<MediaController> getActiveSessions(ComponentName notificationListener) {
        throw new SecurityException("Missing permission to control media.");
    }

    public void addOnActiveSessionsChangedListener(OnActiveSessionsChangedListener sessionListener,
            ComponentName notificationListener) {
        addOnActiveSessionsChangedListener(sessionListener, notificationListener, null);
    }

    public void addOnActiveSessionsChangedListener(OnActiveSessionsChangedListener sessionListener,
            ComponentName notificationListener, Handler handler) {
        if (sessionListener == null) throw new IllegalArgumentException("listener may not be null");
        throw new SecurityException("Missing permission to control media.");
    }

    public void removeOnActiveSessionsChangedListener(OnActiveSessionsChangedListener sessionListener) {
        if (sessionListener == null) throw new IllegalArgumentException("listener may not be null");
    }

    public boolean isTrustedForMediaControl(RemoteUserInfo userInfo) { return false; }

    public List<MediaSession.Token> getSession2Tokens() { return Collections.emptyList(); }

    public interface OnActiveSessionsChangedListener {
        void onActiveSessionsChanged(List<MediaController> controllers);
    }

    /** The package, pid and uid of a session's controller. */
    public static final class RemoteUserInfo {
        private final String mPackageName;
        private final int mPid;
        private final int mUid;

        public RemoteUserInfo(String packageName, int pid, int uid) {
            mPackageName = packageName;
            mPid = pid;
            mUid = uid;
        }

        public String getPackageName() { return mPackageName; }
        public int getPid() { return mPid; }
        public int getUid() { return mUid; }
    }
}
