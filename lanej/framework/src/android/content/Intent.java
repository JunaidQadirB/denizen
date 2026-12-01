package android.content;

import android.net.Uri;
import android.os.Bundle;

/** A request to start a component. Explicit Intents within the app are delivered. */
public class Intent implements Cloneable, android.os.Parcelable {
    public static final String ACTION_MAIN = "android.intent.action.MAIN";
    public static final String ACTION_VIEW = "android.intent.action.VIEW";
    public static final String ACTION_EDIT = "android.intent.action.EDIT";
    public static final String ACTION_INSERT = "android.intent.action.INSERT";
    public static final String ACTION_INSERT_OR_EDIT = "android.intent.action.INSERT_OR_EDIT";
    public static final String ACTION_PICK = "android.intent.action.PICK";
    public static final String ACTION_SEND = "android.intent.action.SEND";
    public static final String CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER";
    public static final String CATEGORY_DEFAULT = "android.intent.category.DEFAULT";
    public static final String EXTRA_TEXT = "android.intent.extra.TEXT";
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000;
    public static final int FLAG_ACTIVITY_CLEAR_TOP = 0x04000000;
    public static final int FLAG_ACTIVITY_SINGLE_TOP = 0x20000000;
    public static final int FLAG_ACTIVITY_CLEAR_TASK = 0x00008000;
    public static final int FLAG_ACTIVITY_NO_HISTORY = 0x40000000;
    public static final int FLAG_ACTIVITY_REORDER_TO_FRONT = 0x00020000;
    public static final int FLAG_GRANT_READ_URI_PERMISSION = 0x00000001;
    public static final String ACTION_SENDTO = "android.intent.action.SENDTO";
    public static final String ACTION_CHOOSER = "android.intent.action.CHOOSER";
    public static final String ACTION_SCREEN_ON = "android.intent.action.SCREEN_ON";
    public static final String ACTION_SCREEN_OFF = "android.intent.action.SCREEN_OFF";
    public static final String ACTION_BATTERY_CHANGED = "android.intent.action.BATTERY_CHANGED";
    public static final String ACTION_CONFIGURATION_CHANGED = "android.intent.action.CONFIGURATION_CHANGED";
    public static final String ACTION_LOCALE_CHANGED = "android.intent.action.LOCALE_CHANGED";
    public static final String EXTRA_SUBJECT = "android.intent.extra.SUBJECT";
    public static final String EXTRA_EMAIL = "android.intent.extra.EMAIL";
    public static final String EXTRA_STREAM = "android.intent.extra.STREAM";
    public static final String EXTRA_TITLE = "android.intent.extra.TITLE";
    public static final String CATEGORY_BROWSABLE = "android.intent.category.BROWSABLE";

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

    public Intent(String action, Uri uri, Context packageContext, Class<?> cls) {
        this.action = action;
        this.data = uri;
        this.component = new ComponentName(packageContext, cls);
    }

    public Intent(Intent o) {
        action = o.action;
        data = o.data;
        type = o.type;
        component = o.component;
        extras = o.extras == null ? null : new Bundle(o.extras);
        flags = o.flags;
        mPackage = o.mPackage;
        mCategories = o.mCategories == null ? null : new java.util.LinkedHashSet<>(o.mCategories);
    }

    @Override
    public Object clone() { return new Intent(this); }

    /** As on Android: same action, data, type, package, component and categories (extras ignored). */
    public boolean filterEquals(Intent other) {
        return other != null && java.util.Objects.equals(action, other.action) && java.util.Objects.equals(data, other.data)
                && java.util.Objects.equals(type, other.type) && java.util.Objects.equals(mPackage, other.mPackage)
                && java.util.Objects.equals(component, other.component)
                && java.util.Objects.equals(mCategories, other.mCategories);
    }

    public int filterHashCode() {
        return java.util.Objects.hash(action, data, type, mPackage, component, mCategories);
    }

    public String getAction() { return action; }
    public Intent setAction(String action) { this.action = action; return this; }
    public Uri getData() { return data; }
    public Intent setData(Uri data) { this.data = data; return this; }
    public String getType() { return type; }
    public Intent setType(String type) { this.type = type; return this; }

    /** The explicit type, else a content: URI's type from its provider, else null (as Android). */
    public String resolveType(ContentResolver resolver) {
        if (type != null) return type;
        if (data != null && "content".equals(data.getScheme())) return resolver.getType(data);
        return null;
    }

    public String resolveType(Context context) { return resolveType(context.getContentResolver()); }

    /** The type when it matters for resolving the Intent: null for an explicit component, as Android. */
    public String resolveTypeIfNeeded(ContentResolver resolver) {
        return component != null ? type : resolveType(resolver);
    }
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
    public Intent addCategory(String category) {
        if (mCategories == null) mCategories = new java.util.LinkedHashSet<>();
        mCategories.add(category);
        return this;
    }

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
    public Intent replaceExtras(Bundle values) { extras = values != null ? new Bundle(values) : null; return this; }
    public Intent replaceExtras(Intent src) { extras = src.extras != null ? new Bundle(src.extras) : null; return this; }

    public Intent putExtra(String name, String[] value) { ensureExtras().putStringArray(name, value); return this; }
    public Intent putExtra(String name, int[] value) { ensureExtras().putIntArray(name, value); return this; }
    public Intent putExtra(String name, long[] value) { ensureExtras().putLongArray(name, value); return this; }
    public Intent putExtra(String name, boolean[] value) { ensureExtras().putBooleanArray(name, value); return this; }
    public Intent putExtra(String name, byte[] value) { ensureExtras().putByteArray(name, value); return this; }
    public Intent putExtra(String name, double value) { ensureExtras().putDouble(name, value); return this; }
    public Intent putExtra(String name, short value) { ensureExtras().putShort(name, value); return this; }
    public Intent putExtra(String name, byte value) { ensureExtras().putByte(name, value); return this; }
    public Intent putExtra(String name, char value) { ensureExtras().putChar(name, value); return this; }
    public Intent putExtra(String name, android.os.Parcelable value) { ensureExtras().putParcelable(name, value); return this; }
    public Intent putExtra(String name, java.io.Serializable value) { ensureExtras().putSerializable(name, value); return this; }
    public Intent putStringArrayListExtra(String name, java.util.ArrayList<String> value) { ensureExtras().putStringArrayList(name, value); return this; }
    public Intent putIntegerArrayListExtra(String name, java.util.ArrayList<Integer> value) { ensureExtras().putIntegerArrayList(name, value); return this; }
    public Intent putExtras(Intent src) { if (src.extras != null) ensureExtras().putAll(src.extras); return this; }
    public void removeExtra(String name) { if (extras != null) extras.remove(name); }
    public String[] getStringArrayExtra(String name) { return extras == null ? null : extras.getStringArray(name); }
    public int[] getIntArrayExtra(String name) { return extras == null ? null : extras.getIntArray(name); }
    public long[] getLongArrayExtra(String name) { return extras == null ? null : extras.getLongArray(name); }
    public byte[] getByteArrayExtra(String name) { return extras == null ? null : extras.getByteArray(name); }
    public double getDoubleExtra(String name, double def) { return extras == null ? def : extras.getDouble(name, def); }
    public java.io.Serializable getSerializableExtra(String name) { return extras == null ? null : extras.getSerializable(name); }
    public <T extends android.os.Parcelable> T getParcelableExtra(String name) { return extras == null ? null : extras.<T>getParcelable(name); }
    public java.util.ArrayList<String> getStringArrayListExtra(String name) { return extras == null ? null : extras.getStringArrayList(name); }

    private String mPackage;
    private java.util.Set<String> mCategories;

    public Intent setPackage(String packageName) { mPackage = packageName; return this; }

    public ComponentName resolveActivity(android.content.pm.PackageManager pm) {
        if (component != null) return component;
        android.content.pm.ResolveInfo info = pm.resolveActivity(this, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return info == null ? null : new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
    }

    /**
     * An <intent> element of a resource XML (preference screens, shortcuts): android:action,
     * data, mimeType, targetPackage and targetClass, with <category> and <extra> children.
     */
    public static Intent parseIntent(android.content.res.Resources resources,
            org.xmlpull.v1.XmlPullParser parser, android.util.AttributeSet attrs)
            throws org.xmlpull.v1.XmlPullParserException, java.io.IOException {
        Intent intent = new Intent();
        String pkg = xmlString(resources, attrs, "targetPackage");
        String cls = xmlString(resources, attrs, "targetClass");
        if (pkg != null && cls != null) intent.setComponent(new ComponentName(pkg, cls));
        intent.setAction(xmlString(resources, attrs, "action"));
        String data = xmlString(resources, attrs, "data");
        String mime = xmlString(resources, attrs, "mimeType");
        intent.setDataAndType(data == null ? null : Uri.parse(data), mime);
        int depth = parser.getDepth();
        int type;
        while ((type = parser.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT
                && (type != org.xmlpull.v1.XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (type != org.xmlpull.v1.XmlPullParser.START_TAG) continue;
            String tag = parser.getName();
            if ("category".equals(tag)) {
                String c = xmlString(resources, attrs, "name");
                if (c != null) intent.addCategory(c);
            } else if ("extra".equals(tag)) {
                String name = xmlString(resources, attrs, "name");
                String value = xmlString(resources, attrs, "value");
                if (name != null) intent.putExtra(name, value);
            }
            // Skip the element's own children.
            int inner = parser.getDepth();
            while ((type = parser.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT
                    && (type != org.xmlpull.v1.XmlPullParser.END_TAG || parser.getDepth() > inner)) {}
        }
        return intent;
    }

    /** An android: attribute of the current element by name, references resolved; null if absent. */
    private static String xmlString(android.content.res.Resources res, android.util.AttributeSet attrs, String name) {
        for (int i = 0; i < attrs.getAttributeCount(); i++) {
            if (!name.equals(attrs.getAttributeName(i))) continue;
            int ref = attrs.getAttributeResourceValue(i, 0);
            if (ref != 0 && res != null) {
                try {
                    return res.getString(ref);
                } catch (RuntimeException e) {
                    // not a string resource: fall back to the raw value
                }
            }
            return attrs.getAttributeValue(i);
        }
        return null;
    }

    public static Intent makeMainActivity(ComponentName mainActivity) {
        return new Intent(ACTION_MAIN).setComponent(mainActivity).addCategory(CATEGORY_LAUNCHER);
    }

    public static Intent makeRestartActivityTask(ComponentName mainActivity) {
        return makeMainActivity(mainActivity).addFlags(FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK);
    }
    public String getPackage() { return mPackage; }
    public boolean hasCategory(String category) { return mCategories != null && mCategories.contains(category); }
    public java.util.Set<String> getCategories() { return mCategories; }
    public void removeCategory(String category) { if (mCategories != null) mCategories.remove(category); }
    public Intent setDataAndType(Uri data, String type) { this.data = data; this.type = type; return this; }
    public String getDataString() { return data == null ? null : data.toString(); }
    public String getScheme() { return data == null ? null : data.getScheme(); }
    public Intent setExtrasClassLoader(ClassLoader loader) { return this; }

    public static Intent createChooser(Intent target, CharSequence title) {
        return new Intent("android.intent.action.CHOOSER").putExtra("android.intent.extra.INTENT", (android.os.Parcelable) target)
                .putExtra("android.intent.extra.TITLE", title);
    }

    public Bundle getExtras() { return extras == null ? null : new Bundle(extras); }
    public boolean hasExtra(String name) { return extras != null && extras.containsKey(name); }
    public String getStringExtra(String name) { return extras == null ? null : extras.getString(name); }
    public CharSequence getCharSequenceExtra(String name) { return getStringExtra(name); }
    public int getIntExtra(String name, int def) { return extras == null ? def : extras.getInt(name, def); }
    public long getLongExtra(String name, long def) { return extras == null ? def : extras.getLong(name, def); }
    public boolean getBooleanExtra(String name, boolean def) { return extras == null ? def : extras.getBoolean(name, def); }
    public float getFloatExtra(String name, float def) { return extras == null ? def : extras.getFloat(name, def); }
    public Bundle getBundleExtra(String name) { return extras == null ? null : extras.getBundle(name); }

    public static final android.os.Parcelable.Creator<Intent> CREATOR = new android.os.Parcelable.Creator<Intent>() {
        @Override public Intent createFromParcel(android.os.Parcel in) { return in.readParcelable(null); }
        @Override public Intent[] newArray(int size) { return new Intent[size]; }
    };

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeParcelable(new Intent(this), flags); }

    @Override
    public String toString() {
        return "Intent { " + (action != null ? "act=" + action + " " : "")
                + (data != null ? "dat=" + data + " " : "")
                + (component != null ? "cmp=" + component.flattenToString() + " " : "") + "}";
    }
}
