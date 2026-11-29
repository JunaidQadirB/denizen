package android.app;

import java.util.Collections;
import java.util.Map;

/** How an earlier process of this app started. None are recorded here, so none are ever reported. */
public final class ApplicationStartInfo {
    public static final int START_TYPE_UNSET = 0;
    public static final int START_TYPE_COLD = 1;
    public static final int START_TYPE_WARM = 2;
    public static final int START_TYPE_HOT = 3;

    private ApplicationStartInfo() {}

    public int getStartType() { return START_TYPE_UNSET; }
    public Map<Integer, Long> getStartupTimestamps() { return Collections.emptyMap(); }
}
