package android.content.pm;

import android.content.Intent;
import android.content.IntentSender;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Launcher shortcuts. The Mac has no launcher to show them, so dynamic shortcuts are kept (an
 * app reads its own back) and pinning is not supported.
 */
public class ShortcutManager {
    private final Map<String, ShortcutInfo> mDynamic = new LinkedHashMap<>();

    /** @hide */
    public ShortcutManager() {}

    public synchronized boolean setDynamicShortcuts(List<ShortcutInfo> shortcuts) {
        mDynamic.clear();
        for (ShortcutInfo s : shortcuts) mDynamic.put(s.getId(), s);
        return true;
    }

    public synchronized boolean addDynamicShortcuts(List<ShortcutInfo> shortcuts) {
        for (ShortcutInfo s : shortcuts) mDynamic.put(s.getId(), s);
        return true;
    }

    public synchronized boolean updateShortcuts(List<ShortcutInfo> shortcuts) {
        for (ShortcutInfo s : shortcuts) {
            if (mDynamic.containsKey(s.getId())) mDynamic.put(s.getId(), s);
        }
        return true;
    }

    public synchronized void removeDynamicShortcuts(List<String> ids) { for (String id : ids) mDynamic.remove(id); }
    public synchronized void removeAllDynamicShortcuts() { mDynamic.clear(); }
    public synchronized List<ShortcutInfo> getDynamicShortcuts() { return new ArrayList<>(mDynamic.values()); }
    public List<ShortcutInfo> getPinnedShortcuts() { return new ArrayList<>(); }
    public List<ShortcutInfo> getManifestShortcuts() { return new ArrayList<>(); }
    public int getMaxShortcutCountPerActivity() { return 5; }
    public boolean isRateLimitingActive() { return false; }
    public void reportShortcutUsed(String shortcutId) {}
    public void disableShortcuts(List<String> shortcutIds) {}
    public void enableShortcuts(List<String> shortcutIds) {}
    public boolean isRequestPinShortcutSupported() { return false; }
    public boolean requestPinShortcut(ShortcutInfo shortcut, IntentSender resultIntent) { return false; }
    public Intent createShortcutResultIntent(ShortcutInfo shortcut) { return new Intent(); }
}
