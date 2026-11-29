package android.content;

import android.net.Uri;
import android.os.Bundle;

/** A request to start a component. Explicit Intents within the app are delivered. */
public class Intent implements Cloneable {
    public static final String ACTION_MAIN = "android.intent.action.MAIN";
    public static final String ACTION_VIEW = "android.intent.action.VIEW";
    public static final String ACTION_SEND = "android.intent.action.SEND";
    public static final String CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER";
    public static final String CATEGORY_DEFAULT = "android.intent.category.DEFAULT";
    public static final String EXTRA_TEXT = "android.intent.extra.TEXT";
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000;
    public static final int FLAG_ACTIVITY_CLEAR_TOP = 0x04000000;
    public static final int FLAG_ACTIVITY_SINGLE_TOP = 0x20000000;

    private String action;
    private Uri data;
    private String type;
    private ComponentName component;
    private Bundle extras;
    private int flags;

    public Intent() {}

    public Intent(String action) {
        this.action = action;
    }

    public Intent(String action, Uri uri) {
        this.action = action;
        this.data = uri;
    }

    public Intent(Context packageContext, Class<?> cls) {
        this.component = new ComponentName(packageContext, cls);
    }

    public Intent(Intent o) {
        action = o.action;
        data = o.data;
        type = o.type;
        component = o.component;
        extras = o.extras == null ? null : new Bundle(o.extras);
        flags = o.flags;
    }

    @Override
    public Object clone() { return new Intent(this); }

    public String getAction() { return action; }
    public Intent setAction(String action) { this.action = action; return this; }
    public Uri getData() { return data; }
    public Intent setData(Uri data) { this.data = data; return this; }
    public String getType() { return type; }
    public Intent setType(String type) { this.type = type; return this; }
    public ComponentName getComponent() { return component; }
    public Intent setComponent(ComponentName component) { this.component = component; return this; }

    public Intent setClass(Context packageContext, Class<?> cls) {
        component = new ComponentName(packageContext, cls);
        return this;
    }

    public Intent setClassName(Context packageContext, String className) {
        component = new ComponentName(packageContext, className);
        return this;
    }

    public Intent setClassName(String packageName, String className) {
        component = new ComponentName(packageName, className);
        return this;
    }

    public int getFlags() { return flags; }
    public Intent setFlags(int flags) { this.flags = flags; return this; }
    public Intent addFlags(int flags) { this.flags |= flags; return this; }
    public Intent addCategory(String category) { return this; }

    private Bundle ensureExtras() {
        if (extras == null) extras = new Bundle();
        return extras;
    }

    public Intent putExtra(String name, String value) { ensureExtras().putString(name, value); return this; }
    public Intent putExtra(String name, CharSequence value) { ensureExtras().putString(name, value == null ? null : value.toString()); return this; }
    public Intent putExtra(String name, int value) { ensureExtras().putInt(name, value); return this; }
    public Intent putExtra(String name, long value) { ensureExtras().putLong(name, value); return this; }
    public Intent putExtra(String name, boolean value) { ensureExtras().putBoolean(name, value); return this; }
    public Intent putExtra(String name, float value) { ensureExtras().putFloat(name, value); return this; }
    public Intent putExtra(String name, Bundle value) { ensureExtras().putBundle(name, value); return this; }
    public Intent putExtras(Bundle values) { ensureExtras().putAll(values); return this; }

    public Bundle getExtras() { return extras == null ? null : new Bundle(extras); }
    public boolean hasExtra(String name) { return extras != null && extras.containsKey(name); }
    public String getStringExtra(String name) { return extras == null ? null : extras.getString(name); }
    public CharSequence getCharSequenceExtra(String name) { return getStringExtra(name); }
    public int getIntExtra(String name, int def) { return extras == null ? def : extras.getInt(name, def); }
    public long getLongExtra(String name, long def) { return extras == null ? def : extras.getLong(name, def); }
    public boolean getBooleanExtra(String name, boolean def) { return extras == null ? def : extras.getBoolean(name, def); }
    public float getFloatExtra(String name, float def) { return extras == null ? def : extras.getFloat(name, def); }
    public Bundle getBundleExtra(String name) { return extras == null ? null : extras.getBundle(name); }

    @Override
    public String toString() {
        return "Intent { " + (action != null ? "act=" + action + " " : "")
                + (data != null ? "dat=" + data + " " : "")
                + (component != null ? "cmp=" + component.flattenToString() + " " : "") + "}";
    }
}
