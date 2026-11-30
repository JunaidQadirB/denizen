package android.animation;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.util.AttributeSet;
import android.util.StateSet;
import android.util.TypedValue;
import android.util.Xml;
import android.view.animation.AnimationUtils;
import java.io.IOException;
import java.util.ArrayList;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Builds animators from animator XML resources: {@code <set>}, {@code <objectAnimator>},
 * {@code <animator>} and, for state list animators, {@code <selector>} of {@code <item>}s.
 * Values go through the theme, so {@code @dimen/}, {@code @integer/} and {@code ?attr/}
 * references resolve as on Android. Material components (AppBarLayout's lift elevation,
 * the FAB's motion specs) load theirs this way.
 */
public class AnimatorInflater {
    // android.R.attr, as published in the SDK's android.jar.
    private static final int ATTR_INTERPOLATOR = 0x01010141;
    private static final int ATTR_DURATION = 0x01010198;
    private static final int ATTR_START_OFFSET = 0x010101be;
    private static final int ATTR_REPEAT_COUNT = 0x010101bf;
    private static final int ATTR_REPEAT_MODE = 0x010101c0;
    private static final int ATTR_VALUE_FROM = 0x010102de;
    private static final int ATTR_VALUE_TO = 0x010102df;
    private static final int ATTR_VALUE_TYPE = 0x010102e0;
    private static final int ATTR_PROPERTY_NAME = 0x010102e1;
    private static final int ATTR_ORDERING = 0x010102e2;

    private static final int[] ANIMATOR_ATTRS = {
        ATTR_INTERPOLATOR, ATTR_DURATION, ATTR_START_OFFSET, ATTR_REPEAT_COUNT, ATTR_REPEAT_MODE,
        ATTR_VALUE_FROM, ATTR_VALUE_TO, ATTR_VALUE_TYPE, ATTR_PROPERTY_NAME,
    };
    private static final int A_INTERPOLATOR = 0, A_DURATION = 1, A_START_OFFSET = 2, A_REPEAT_COUNT = 3,
            A_REPEAT_MODE = 4, A_VALUE_FROM = 5, A_VALUE_TO = 6, A_VALUE_TYPE = 7, A_PROPERTY_NAME = 8;

    private static final int VALUE_TYPE_FLOAT = 0, VALUE_TYPE_INT = 1, VALUE_TYPE_COLOR = 3, VALUE_TYPE_UNDEFINED = 4;

    public AnimatorInflater() {}

    public static Animator loadAnimator(Context context, int id) throws Resources.NotFoundException {
        return loadAnimator(context.getResources(), context.getTheme(), id);
    }

    public static Animator loadAnimator(Resources resources, Resources.Theme theme, int id)
            throws Resources.NotFoundException {
        try (XmlResourceParser parser = resources.getAnimation(id)) {
            return createAnimatorFromXml(resources, theme, parser, Xml.asAttributeSet(parser), null, false);
        } catch (XmlPullParserException | IOException e) {
            Resources.NotFoundException nfe = new Resources.NotFoundException(
                    "Can't load animation resource ID #0x" + Integer.toHexString(id));
            nfe.initCause(e);
            throw nfe;
        }
    }

    public static StateListAnimator loadStateListAnimator(Context context, int id)
            throws Resources.NotFoundException {
        Resources resources = context.getResources();
        Resources.Theme theme = context.getTheme();
        try (XmlResourceParser parser = resources.getAnimation(id)) {
            AttributeSet attrs = Xml.asAttributeSet(parser);
            StateListAnimator result = new StateListAnimator();
            int type;
            while ((type = parser.next()) != XmlPullParser.END_DOCUMENT) {
                if (type != XmlPullParser.START_TAG || !"item".equals(parser.getName())) continue;
                int[] states = StateSet.extractStateSet(attrs);
                Animator animator = null;
                // An <item> holds its animator inline (or names one with android:animation, rarely used).
                int depth = parser.getDepth();
                while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                        && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
                    if (type == XmlPullParser.START_TAG && animator == null) {
                        animator = createAnimatorFromXml(resources, theme, parser, attrs, null, true);
                    }
                }
                if (animator != null) result.addState(states, animator);
            }
            return result;
        } catch (XmlPullParserException | IOException e) {
            Resources.NotFoundException nfe = new Resources.NotFoundException(
                    "Can't load state list animator resource ID #0x" + Integer.toHexString(id));
            nfe.initCause(e);
            throw nfe;
        }
    }

    /**
     * Reads the animator at the parser's position (or the next one, when it's before the root),
     * through its end tag. With {@code atTag} the parser is already on that animator's start tag.
     */
    private static Animator createAnimatorFromXml(Resources res, Resources.Theme theme, XmlPullParser parser,
            AttributeSet attrs, AnimatorSet parent, boolean atTag) throws XmlPullParserException, IOException {
        if (!atTag) {
            int type;
            while ((type = parser.next()) != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) {}
            if (type != XmlPullParser.START_TAG) return null;
        }
        String name = parser.getName();
        int depth = parser.getDepth();
        Animator anim;
        if ("set".equals(name)) {
            AnimatorSet set = new AnimatorSet();
            TypedArray a = obtain(res, theme, attrs, new int[] {ATTR_ORDERING, ATTR_DURATION, ATTR_START_OFFSET});
            boolean sequential = a.getInt(0, 0) == 1;
            long duration = a.getInt(1, -1);
            long offset = a.getInt(2, 0);
            a.recycle();
            ArrayList<Animator> children = new ArrayList<>();
            int type;
            while ((type = parser.next()) != XmlPullParser.END_DOCUMENT
                    && (type != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
                if (type == XmlPullParser.START_TAG) {
                    Animator child = createAnimatorFromXml(res, theme, parser, attrs, set, true);
                    if (child != null) children.add(child);
                }
            }
            if (sequential) set.playSequentially(children);
            else set.playTogether(children);
            if (duration >= 0) set.setDuration(duration);
            if (offset > 0) set.setStartDelay(offset);
            return set;
        } else if ("objectAnimator".equals(name) || "animator".equals(name)) {
            anim = "objectAnimator".equals(name) ? new ObjectAnimator() : new ValueAnimator();
            configure(res, theme, attrs, (ValueAnimator) anim);
        } else {
            // <propertyValuesHolder>, <keyframe>, path animators: not read yet; a no-op animator
            // keeps timing and listeners working.
            anim = new ValueAnimator();
            ((ValueAnimator) anim).setFloatValues(0f, 1f);
        }
        skipToEnd(parser, depth);
        return anim;
    }

    private static void configure(Resources res, Resources.Theme theme, AttributeSet attrs, ValueAnimator anim) {
        TypedArray a = obtain(res, theme, attrs, ANIMATOR_ATTRS);
        anim.setDuration(a.getInt(A_DURATION, 300));
        anim.setStartDelay(a.getInt(A_START_OFFSET, 0));
        anim.setRepeatCount(a.getInt(A_REPEAT_COUNT, 0));
        anim.setRepeatMode(a.getInt(A_REPEAT_MODE, ValueAnimator.RESTART));
        int interpolator = a.getResourceId(A_INTERPOLATOR, 0);
        if (interpolator != 0) {
            anim.setInterpolator(AnimationUtils.loadInterpolator(res, theme, interpolator));
        }
        if (anim instanceof ObjectAnimator) {
            String property = a.getString(A_PROPERTY_NAME);
            if (property != null) ((ObjectAnimator) anim).setPropertyName(property);
        }
        TypedValue from = a.peekValue(A_VALUE_FROM);
        TypedValue to = a.peekValue(A_VALUE_TO);
        int valueType = a.getInt(A_VALUE_TYPE, VALUE_TYPE_UNDEFINED);
        if (valueType == VALUE_TYPE_UNDEFINED) {
            valueType = isColor(from) || isColor(to) ? VALUE_TYPE_COLOR : VALUE_TYPE_FLOAT;
        }
        if (from != null || to != null) {
            if (valueType == VALUE_TYPE_FLOAT) {
                float f = floatOf(res, from), t = floatOf(res, to);
                if (from != null && to != null) anim.setFloatValues(f, t);
                else anim.setFloatValues(to != null ? t : f);
            } else {
                int f = from != null ? from.data : 0, t = to != null ? to.data : 0;
                if (from != null && to != null) anim.setIntValues(f, t);
                else anim.setIntValues(to != null ? t : f);
                if (valueType == VALUE_TYPE_COLOR) anim.setEvaluator(ArgbEvaluator.getInstance());
            }
        }
        a.recycle();
    }

    private static boolean isColor(TypedValue v) {
        return v != null && v.type >= TypedValue.TYPE_FIRST_COLOR_INT && v.type <= TypedValue.TYPE_LAST_COLOR_INT;
    }

    private static float floatOf(Resources res, TypedValue v) {
        if (v == null) return 0f;
        switch (v.type) {
            case TypedValue.TYPE_FLOAT: return Float.intBitsToFloat(v.data);
            case TypedValue.TYPE_DIMENSION: return v.getDimension(res.getDisplayMetrics());
            default: return v.data;
        }
    }

    private static TypedArray obtain(Resources res, Resources.Theme theme, AttributeSet attrs, int[] wanted) {
        return theme != null ? theme.obtainStyledAttributes(attrs, wanted, 0, 0) : res.obtainAttributes(attrs, wanted);
    }

    /** From the start tag at {@code depth}, moves past its children onto its end tag. */
    private static void skipToEnd(XmlPullParser parser, int depth) throws XmlPullParserException, IOException {
        int type = parser.getEventType();
        while (!(type == XmlPullParser.END_TAG && parser.getDepth() == depth) && type != XmlPullParser.END_DOCUMENT) {
            type = parser.next();
        }
    }
}
