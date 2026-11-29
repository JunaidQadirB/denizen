package android.animation;

import android.util.Property;
import java.lang.ref.WeakReference;

/** A ValueAnimator that writes its values into a target's properties. */
public final class ObjectAnimator extends ValueAnimator {
    private WeakReference<Object> mTarget;
    private String mPropertyName;
    private Property mProperty;

    public ObjectAnimator() {}

    public static ObjectAnimator ofFloat(Object target, String propertyName, float... values) {
        ObjectAnimator a = new ObjectAnimator();
        a.setTarget(target);
        a.setValues(PropertyValuesHolder.ofFloat(propertyName, values));
        a.mPropertyName = propertyName;
        return a;
    }

    public static <T> ObjectAnimator ofFloat(T target, Property<T, Float> property, float... values) {
        ObjectAnimator a = new ObjectAnimator();
        a.setTarget(target);
        a.setValues(PropertyValuesHolder.ofFloat(property, values));
        a.mProperty = property;
        return a;
    }

    public static ObjectAnimator ofInt(Object target, String propertyName, int... values) {
        ObjectAnimator a = new ObjectAnimator();
        a.setTarget(target);
        a.setValues(PropertyValuesHolder.ofInt(propertyName, values));
        a.mPropertyName = propertyName;
        return a;
    }

    public static <T> ObjectAnimator ofInt(T target, Property<T, Integer> property, int... values) {
        ObjectAnimator a = new ObjectAnimator();
        a.setTarget(target);
        a.setValues(PropertyValuesHolder.ofInt(property, values));
        a.mProperty = property;
        return a;
    }

    public static ObjectAnimator ofArgb(Object target, String propertyName, int... values) {
        ObjectAnimator a = ofInt(target, propertyName, values);
        a.setEvaluator(ArgbEvaluator.getInstance());
        return a;
    }

    public static ObjectAnimator ofObject(Object target, String propertyName, TypeEvaluator evaluator, Object... values) {
        ObjectAnimator a = new ObjectAnimator();
        a.setTarget(target);
        a.setValues(PropertyValuesHolder.ofObject(propertyName, evaluator, values));
        a.mPropertyName = propertyName;
        return a;
    }

    public static ObjectAnimator ofPropertyValuesHolder(Object target, PropertyValuesHolder... values) {
        ObjectAnimator a = new ObjectAnimator();
        a.setTarget(target);
        a.setValues(values);
        return a;
    }

    @Override public void setTarget(Object target) { mTarget = target == null ? null : new WeakReference<>(target); }
    public Object getTarget() { return mTarget == null ? null : mTarget.get(); }
    public void setPropertyName(String propertyName) { mPropertyName = propertyName; if (mValues != null && mValues.length > 0) mValues[0].setPropertyName(propertyName); }
    public String getPropertyName() { return mPropertyName != null ? mPropertyName : mProperty != null ? mProperty.getName() : null; }
    public void setProperty(Property property) { mProperty = property; if (mValues != null && mValues.length > 0) mValues[0].setProperty(property); }
    public void setAutoCancel(boolean cancel) {}

    @Override
    public void setFloatValues(float... values) {
        if (mValues == null || mValues.length == 0) {
            setValues(mProperty != null ? PropertyValuesHolder.ofFloat(mProperty, values)
                    : PropertyValuesHolder.ofFloat(mPropertyName, values));
        } else {
            super.setFloatValues(values);
        }
    }

    @Override
    public void setIntValues(int... values) {
        if (mValues == null || mValues.length == 0) {
            setValues(mProperty != null ? PropertyValuesHolder.ofInt(mProperty, values)
                    : PropertyValuesHolder.ofInt(mPropertyName, values));
        } else {
            super.setIntValues(values);
        }
    }

    @Override
    public ObjectAnimator setDuration(long duration) {
        super.setDuration(duration);
        return this;
    }

    @Override
    void animateValue(float fraction) {
        Object target = getTarget();
        if (mTarget != null && target == null) {
            cancel();
            return;
        }
        super.animateValue(fraction);
        if (target != null && mValues != null) {
            for (PropertyValuesHolder h : mValues) h.setAnimatedValue(target);
        }
    }

    @Override
    public ObjectAnimator clone() { return (ObjectAnimator) super.clone(); }
}
