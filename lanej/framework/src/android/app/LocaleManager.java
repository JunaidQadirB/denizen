package android.app;

import android.os.LocaleList;

/** Per-app language: kept for the app's own reads; the app follows the Mac's language otherwise. */
public class LocaleManager {
    private LocaleList mApplicationLocales = LocaleList.getEmptyLocaleList();

    /** @hide */
    public LocaleManager() {}

    public LocaleList getApplicationLocales() { return mApplicationLocales; }
    public void setApplicationLocales(LocaleList locales) { mApplicationLocales = locales; }
    public LocaleList getSystemLocales() { return LocaleList.getDefault(); }
}
