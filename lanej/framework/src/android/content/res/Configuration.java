package android.content.res;

import android.os.LocaleList;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.Locale;

/** The device configuration resources are chosen for (fixed while an app runs here). */
public final class Configuration implements Parcelable, Comparable<Configuration> {
    public static final int ORIENTATION_UNDEFINED = 0;
    public static final int ORIENTATION_PORTRAIT = 1;
    public static final int ORIENTATION_LANDSCAPE = 2;
    public static final int UI_MODE_TYPE_MASK = 0x0f;
    public static final int UI_MODE_TYPE_UNDEFINED = 0x00;
    public static final int UI_MODE_TYPE_NORMAL = 0x01;
    public static final int UI_MODE_NIGHT_MASK = 0x30;
    public static final int UI_MODE_NIGHT_UNDEFINED = 0x00;
    public static final int UI_MODE_NIGHT_NO = 0x10;
    public static final int UI_MODE_NIGHT_YES = 0x20;
    public static final int SCREENLAYOUT_SIZE_MASK = 0x0f;
    public static final int SCREENLAYOUT_SIZE_UNDEFINED = 0x00;
    public static final int SCREENLAYOUT_SIZE_SMALL = 0x01;
    public static final int SCREENLAYOUT_SIZE_NORMAL = 0x02;
    public static final int SCREENLAYOUT_SIZE_LARGE = 0x03;
    public static final int SCREENLAYOUT_SIZE_XLARGE = 0x04;
    public static final int SCREENLAYOUT_LONG_MASK = 0x30;
    public static final int SCREENLAYOUT_LONG_NO = 0x10;
    public static final int SCREENLAYOUT_LONG_YES = 0x20;
    public static final int SCREENLAYOUT_LAYOUTDIR_MASK = 0xC0;
    public static final int SCREENLAYOUT_LAYOUTDIR_LTR = 0x40;
    public static final int SCREENLAYOUT_LAYOUTDIR_RTL = 0x80;
    public static final int SCREENLAYOUT_ROUND_MASK = 0x300;
    public static final int SCREENLAYOUT_ROUND_NO = 0x100;
    public static final int TOUCHSCREEN_FINGER = 3;
    public static final int KEYBOARD_QWERTY = 2;
    public static final int KEYBOARDHIDDEN_NO = 1;
    public static final int HARDKEYBOARDHIDDEN_NO = 1;
    public static final int NAVIGATION_NONAV = 1;
    public static final int NAVIGATIONHIDDEN_YES = 2;
    public static final int DENSITY_DPI_UNDEFINED = 0;
    public static final int SCREEN_WIDTH_DP_UNDEFINED = 0;
    public static final int SCREEN_HEIGHT_DP_UNDEFINED = 0;
    public static final int SMALLEST_SCREEN_WIDTH_DP_UNDEFINED = 0;
    public static final int COLOR_MODE_UNDEFINED = 0;

    public static final Parcelable.Creator<Configuration> CREATOR = new Parcelable.Creator<Configuration>() {
        @Override public Configuration createFromParcel(Parcel in) { return in.readParcelable(null); }
        @Override public Configuration[] newArray(int size) { return new Configuration[size]; }
    };

    public float fontScale;
    public int mcc;
    public int mnc;
    @Deprecated public Locale locale;
    private LocaleList mLocaleList = LocaleList.getEmptyLocaleList();
    public int screenLayout;
    public int colorMode;
    public int touchscreen;
    public int keyboard;
    public int keyboardHidden;
    public int hardKeyboardHidden;
    public int navigation;
    public int navigationHidden;
    public int orientation;
    public int uiMode;
    public int screenWidthDp;
    public int screenHeightDp;
    public int smallestScreenWidthDp;
    public int densityDpi;

    public Configuration() {}

    public Configuration(Configuration o) {
        setTo(o);
    }

    public void setTo(Configuration o) {
        fontScale = o.fontScale;
        mcc = o.mcc;
        mnc = o.mnc;
        locale = o.locale;
        mLocaleList = o.mLocaleList;
        screenLayout = o.screenLayout;
        colorMode = o.colorMode;
        touchscreen = o.touchscreen;
        keyboard = o.keyboard;
        keyboardHidden = o.keyboardHidden;
        hardKeyboardHidden = o.hardKeyboardHidden;
        navigation = o.navigation;
        navigationHidden = o.navigationHidden;
        orientation = o.orientation;
        uiMode = o.uiMode;
        screenWidthDp = o.screenWidthDp;
        screenHeightDp = o.screenHeightDp;
        smallestScreenWidthDp = o.smallestScreenWidthDp;
        densityDpi = o.densityDpi;
    }

    public void setToDefaults() {
        setTo(new Configuration());
        fontScale = 1f;
    }

    public LocaleList getLocales() { return mLocaleList; }

    public void setLocales(LocaleList locales) {
        mLocaleList = locales == null ? LocaleList.getEmptyLocaleList() : locales;
        locale = mLocaleList.get(0);
    }

    public void setLocale(Locale loc) {
        setLocales(loc == null ? null : new LocaleList(loc));
    }

    public int getLayoutDirection() { return 0; }
    public void setLayoutDirection(Locale loc) {}
    public boolean isLayoutSizeAtLeast(int size) { return (screenLayout & SCREENLAYOUT_SIZE_MASK) >= size; }
    public boolean isScreenRound() { return false; }
    public boolean isScreenWideColorGamut() { return false; }
    public boolean isScreenHdr() { return false; }
    public boolean isNightModeActive() { return (uiMode & UI_MODE_NIGHT_MASK) == UI_MODE_NIGHT_YES; }

    /** Bits of what differs (ActivityInfo.CONFIG_*); one bit per differing field here. */
    public int diff(Configuration o) {
        int d = 0;
        if (fontScale != o.fontScale) d |= 0x40000000;
        if (!mLocaleList.equals(o.mLocaleList)) d |= 0x0004;
        if (orientation != o.orientation) d |= 0x0080;
        if (screenLayout != o.screenLayout) d |= 0x0100;
        if (uiMode != o.uiMode) d |= 0x0200;
        if (screenWidthDp != o.screenWidthDp || screenHeightDp != o.screenHeightDp) d |= 0x0400;
        if (smallestScreenWidthDp != o.smallestScreenWidthDp) d |= 0x0800;
        if (densityDpi != o.densityDpi) d |= 0x1000;
        return d;
    }

    public int updateFrom(Configuration delta) {
        int changed = diff(delta);
        setTo(delta);
        return changed;
    }

    @Override public int compareTo(Configuration that) { return diff(that) == 0 ? 0 : 1; }
    @Override public boolean equals(Object o) { return o instanceof Configuration && equals((Configuration) o); }
    public boolean equals(Configuration that) { return that != null && diff(that) == 0; }
    @Override public int hashCode() { return orientation * 31 + uiMode * 17 + densityDpi + screenWidthDp; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) { dest.writeParcelable(new Configuration(this), flags); }

    @Override
    public String toString() {
        return "{" + fontScale + " " + mLocaleList + " sw" + smallestScreenWidthDp + "dp w" + screenWidthDp
                + "dp h" + screenHeightDp + "dp " + densityDpi + "dpi uimode=" + uiMode + "}";
    }
}
