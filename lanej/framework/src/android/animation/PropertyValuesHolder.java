package android.animation;

import android.util.Property;
import java.lang.reflect.Method;

/** A property and the values it animates through (evenly spaced keyframes). */
public class PropertyValuesHolder implements Cloneable {
    String mPropertyName;
    Property mProperty;
    Object[] mValues;
    TypeEvaluator mEvaluator;
    Object mAnimatedValue;
    private Method mSetter;
    private Class<?> mSetterClass;

    private PropertyValuesHolder(String propertyName) {
        mPropertyName = propertyName;
    }

    private PropertyValuesHolder(Property property) {
        mProperty = property;
        mPropertyName = property.getName();
    }

    public static PropertyValuesHolder ofFloat(String propertyName, float... values) {
        PropertyValuesHolder h = new PropertyValuesHolder(propertyName);
        h.setFloatValues(values);
        return h;
    }

    public static PropertyValuesHolder ofFloat(Property<?, Float> property, float... values) {
        PropertyValuesHolder h = new PropertyValuesHolder(property);
        h.setFloatValues(values);
        return h;
    }

    public static PropertyValuesHolder ofInt(String propertyName, int... values) {
        PropertyValuesHolder h = new PropertyValuesHolder(propertyName);
        h.setIntValues(values);
        return h;
    }

    public static PropertyValuesHolder ofInt(Property<?, Integer> property, int... values) {
        PropertyValuesHolder h = new PropertyValuesHolder(property);
        h.setIntValues(values);
        return h;
    }

    public static PropertyValuesHolder ofObject(String propertyName, TypeEvaluator evaluator, Object... values) {
        PropertyValuesHolder h = new PropertyValuesHolder(propertyName);
        h.setObjectValues(values);
        h.setEvaluator(evaluator);
        return h;
    }

    public static <V> PropertyValuesHolder ofObject(Property property, TypeEvaluator<V> evaluator, V... values) {
        PropertyValuesHolder h = new PropertyValuesHolder(property);
        h.setObjectValues(values);
        h.setEvaluator(evaluator);
        return h;
    }

    public void setFloatValues(float... values) {
        mValues = new Object[values.length];
        for (int i = 0; i < values.length; i++) mValues[i] = values[i];
        if (mEvaluator == null) mEvaluator = new FloatEvaluator();
    }

    public void setIntValues(int... values) {
        mValues = new Object[values.length];
        for (int i = 0; i < values.length; i++) mValues[i] = values[i];
        if (mEvaluator == null) mEvaluator = new IntEvaluator();
    }

    public void setObjectValues(Object... values) { mValues = values.clone(); }
    public void setEvaluator(TypeEvaluator evaluator) { mEvaluator = evaluator; }
    public void setPropertyName(String propertyName) { mPropertyName = propertyName; }
    public String getPropertyName() { return mPropertyName; }
    public void setProperty(Property property) { mProperty = property; mPropertyName = property.getName(); }

    @SuppressWarnings("unchecked")
    void calculateValue(float fraction) {
        if (mValues == null || mValues.length == 0) return;
        if (mValues.length == 1) {
            mAnimatedValue = mValues[0];
            return;
        }
        int segments = mValues.length - 1;
        float f = Math.max(0, Math.min(1, fraction)) * segments;
        int i = Math.min(segments - 1, (int) f);
        float local = f - i;
        if (fraction < 0 || fraction > 1) {
            i = fraction < 0 ? 0 : segments - 1;
            local = fraction < 0 ? fraction * segments : (fraction * segments) - i;
        }
        mAnimatedValue = mEvaluator == null ? mValues[i + (local >= 0.5f ? 1 : 0)]
                : mEvaluator.evaluate(local, mValues[i], mValues[i + 1]);
    }

    Object getAnimatedValue() { return mAnimatedValue; }

    /** Writes the current value into target through the Property or a setter by name. */
    @SuppressWarnings("unchecked")
    void setAnimatedValue(Object target) {
        if (mProperty != null) {
            mProperty.set(target, mAnimatedValue);
            return;
        }
        if (target == null || mPropertyName == null) return;
        try {
            if (mSetter == null || mSetterClass != target.getClass()) {
                mSetterClass = target.getClass();
                mSetter = findSetter(target.getClass());
            }
            if (mSetter != null) mSetter.invoke(target, mAnimatedValue);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Cannot animate " + mPropertyName + " on " + target, e);
        }
    }

    private Method findSetter(Class<?> c) {
        String name = "set" + Character.toUpperCase(mPropertyName.charAt(0)) + mPropertyName.substring(1);
        Class<?> want = mAnimatedValue instanceof Float ? float.class : mAnimatedValue instanceof Integer ? int.class : null;
        for (Method m : c.getMethods()) {
            if (m.getName().equals(name) && m.getParameterTypes().length == 1
                    && (want == null || m.getParameterTypes()[0] == want || !m.getParameterTypes()[0].isPrimitive())) {
                return m;
            }
        }
        return null;
    }

    @Override
    public PropertyValuesHolder clone() {
        try {
            PropertyValuesHolder h = (PropertyValuesHolder) super.clone();
            h.mValues = mValues == null ? null : mValues.clone();
            return h;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
