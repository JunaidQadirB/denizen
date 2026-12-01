package android.content;

import android.os.Parcel;
import android.os.Parcelable;

/** A package plus a class name: an explicit Intent's target. */
public final class ComponentName implements Parcelable, Cloneable, Comparable<ComponentName> {
    private final String pkg;
    private final String cls;

    public ComponentName(String pkg, String cls) {
        if (pkg == null || cls == null) {
            throw new NullPointerException("package and class name must not be null");
        }
        this.pkg = pkg;
        this.cls = cls;
    }

    public ComponentName(Context pkg, String cls) {
        this(pkg.getPackageName(), cls);
    }

    public ComponentName(Context pkg, Class<?> cls) {
        this(pkg.getPackageName(), cls.getName());
    }

    public ComponentName(Parcel in) {
        this(in.readString(), in.readString());
    }

    /** A component of pkg; a class name starting with "." is relative to pkg. */
    public static ComponentName createRelative(String pkg, String cls) {
        if (cls == null || cls.isEmpty()) throw new IllegalArgumentException("class name cannot be empty");
        return new ComponentName(pkg, cls.charAt(0) == '.' ? pkg + cls : cls);
    }

    public static ComponentName createRelative(Context pkg, String cls) {
        return createRelative(pkg.getPackageName(), cls);
    }

    public String getPackageName() { return pkg; }
    public String getClassName() { return cls; }

    public String getShortClassName() {
        return cls.startsWith(pkg + ".") ? cls.substring(pkg.length()) : cls;
    }

    public String flattenToString() { return pkg + "/" + cls; }

    /** As flattenToString, with the class shortened to ".Name" when it is in the package. */
    public String flattenToShortString() { return pkg + "/" + getShortClassName(); }

    public String toShortString() { return "{" + flattenToShortString() + "}"; }

    /**
     * The inverse of flattenToString and flattenToShortString: "pkg/cls", where a class starting
     * with "." is relative to the package. Null when there is no "/" or nothing after it.
     */
    public static ComponentName unflattenFromString(String str) {
        int sep = str.indexOf('/');
        if (sep < 0 || sep + 1 >= str.length()) {
            return null;
        }
        String pkg = str.substring(0, sep);
        String cls = str.substring(sep + 1);
        if (cls.length() > 0 && cls.charAt(0) == '.') {
            cls = pkg + cls;
        }
        return new ComponentName(pkg, cls);
    }

    public static void writeToParcel(ComponentName c, Parcel out) {
        if (c != null) {
            c.writeToParcel(out, 0);
        } else {
            out.writeString(null);
        }
    }

    public static ComponentName readFromParcel(Parcel in) {
        String pkg = in.readString();
        return pkg != null ? new ComponentName(pkg, in.readString()) : null;
    }

    @Override public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel out, int flags) {
        out.writeString(pkg);
        out.writeString(cls);
    }

    public static final Creator<ComponentName> CREATOR = new Creator<ComponentName>() {
        @Override public ComponentName createFromParcel(Parcel in) { return new ComponentName(in); }
        @Override public ComponentName[] newArray(int size) { return new ComponentName[size]; }
    };

    @Override
    public ComponentName clone() {
        return new ComponentName(pkg, cls);
    }

    @Override
    public int compareTo(ComponentName that) {
        int v = pkg.compareTo(that.pkg);
        return v != 0 ? v : cls.compareTo(that.cls);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ComponentName && pkg.equals(((ComponentName) o).pkg)
                && cls.equals(((ComponentName) o).cls);
    }

    @Override
    public int hashCode() { return pkg.hashCode() * 31 + cls.hashCode(); }

    @Override
    public String toString() { return "ComponentInfo{" + flattenToString() + "}"; }
}
