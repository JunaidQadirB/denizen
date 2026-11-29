package android.util;

/** A named, typed property of objects, read and written through get/set. */
public abstract class Property<T, V> {
    private final String mName;
    private final Class<V> mType;

    public Property(Class<V> type, String name) {
        mName = name;
        mType = type;
    }

    public static <T, V> Property<T, V> of(Class<T> hostType, Class<V> valueType, String name) {
        return new ReflectiveProperty<>(hostType, valueType, name);
    }

    public boolean isReadOnly() { return false; }
    public void set(T object, V value) { throw new UnsupportedOperationException("Property " + getName() + " is read-only"); }
    public abstract V get(T object);
    public String getName() { return mName; }
    public Class<V> getType() { return mType; }

    /** A property reached through getX()/setX(…) or isX() by reflection. */
    static final class ReflectiveProperty<T, V> extends Property<T, V> {
        private java.lang.reflect.Method mGetter;
        private java.lang.reflect.Method mSetter;

        ReflectiveProperty(Class<T> host, Class<V> type, String name) {
            super(type, name);
            String cap = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            for (String g : new String[] {"get" + cap, "is" + cap, name}) {
                try {
                    mGetter = host.getMethod(g);
                    break;
                } catch (NoSuchMethodException e) {
                    // Try the next name.
                }
            }
            for (java.lang.reflect.Method m : host.getMethods()) {
                if (m.getName().equals("set" + cap) && m.getParameterTypes().length == 1) {
                    mSetter = m;
                    break;
                }
            }
            if (mGetter == null && mSetter == null) throw new NoSuchPropertyException("No accessor for " + name);
        }

        @Override
        @SuppressWarnings("unchecked")
        public V get(T object) {
            try {
                return mGetter == null ? null : (V) mGetter.invoke(object);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        @Override
        public void set(T object, V value) {
            try {
                mSetter.invoke(object, value);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        @Override public boolean isReadOnly() { return mSetter == null; }
    }
}
