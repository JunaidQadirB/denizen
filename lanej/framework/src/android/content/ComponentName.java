package android.content;

/** A package plus a class name: an explicit Intent's target. */
public final class ComponentName {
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

    public String getPackageName() { return pkg; }
    public String getClassName() { return cls; }

    public String getShortClassName() {
        return cls.startsWith(pkg + ".") ? cls.substring(pkg.length()) : cls;
    }

    public String flattenToString() { return pkg + "/" + cls; }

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
