package android.view.animation;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Xml;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * Loads animations and interpolators. Animation resources are parsed as Android parses them
 * ({@code <set>}, {@code <alpha>}, {@code <scale>}, {@code <rotate>}, {@code <translate>}, each
 * through its XML constructor); interpolator resources map onto the framework interpolators
 * by name.
 */
public class AnimationUtils {
    private AnimationUtils() {}

    public static long currentAnimationTimeMillis() { return SystemClock.uptimeMillis(); }

    public static Animation loadAnimation(Context context, int id) throws Resources.NotFoundException {
        XmlResourceParser parser = null;
        try {
            parser = context.getResources().getAnimation(id);
            return createAnimationFromXml(context, parser, null, Xml.asAttributeSet(parser));
        } catch (XmlPullParserException | IOException e) {
            Resources.NotFoundException rnf = new Resources.NotFoundException(
                    "Can't load animation resource ID #0x" + Integer.toHexString(id));
            rnf.initCause(e);
            throw rnf;
        } finally {
            if (parser != null) parser.close();
        }
    }

    private static Animation createAnimationFromXml(Context c, XmlPullParser parser, AnimationSet parent,
            AttributeSet attrs) throws XmlPullParserException, IOException {
        Animation anim = null;
        int depth = parser.getDepth();
        int type;
        while (((type = parser.next()) != XmlPullParser.END_TAG || parser.getDepth() > depth)
                && type != XmlPullParser.END_DOCUMENT) {
            if (type != XmlPullParser.START_TAG) continue;
            String name = parser.getName();
            switch (name) {
                case "set":
                    anim = new AnimationSet(c, attrs);
                    createAnimationFromXml(c, parser, (AnimationSet) anim, attrs);
                    break;
                case "alpha": anim = new AlphaAnimation(c, attrs); break;
                case "scale": anim = new ScaleAnimation(c, attrs); break;
                case "rotate": anim = new RotateAnimation(c, attrs); break;
                case "translate": anim = new TranslateAnimation(c, attrs); break;
                // API 31+ elements whose effect (clipping, window extension) is not drawn here:
                // their timing still counts in the set.
                case "cliprect":
                case "extend":
                    anim = new TimingOnlyAnimation(c, attrs);
                    break;
                default:
                    throw new RuntimeException("Unknown animation name: " + name);
            }
            if (parent != null) parent.addAnimation(anim);
        }
        return anim;
    }

    /** An element that only contributes timing (duration, offsets, listener calls). */
    private static final class TimingOnlyAnimation extends Animation {
        TimingOnlyAnimation(Context c, AttributeSet attrs) {
            super(c, attrs);
        }
    }

    public static Interpolator loadInterpolator(Context context, int id) {
        return loadInterpolator(context.getResources(), context.getTheme(), id);
    }

    /** @hide on Android; AnimatorInflater uses it. */
    public static Interpolator loadInterpolator(android.content.res.Resources res,
            android.content.res.Resources.Theme theme, int id) {
        String name = res.getResourceEntryName(id);
        if (name.contains("linear")) return new LinearInterpolator();
        if (name.contains("accelerate_decelerate")) return new AccelerateDecelerateInterpolator();
        if (name.contains("fast_out_slow_in")) return new PathInterpolator(0.4f, 0f, 0.2f, 1f);
        if (name.contains("fast_out_linear_in")) return new PathInterpolator(0.4f, 0f, 1f, 1f);
        if (name.contains("linear_out_slow_in")) return new PathInterpolator(0f, 0f, 0.2f, 1f);
        if (name.contains("decelerate")) return new DecelerateInterpolator();
        if (name.contains("accelerate")) return new AccelerateInterpolator();
        if (name.contains("overshoot")) return new OvershootInterpolator();
        if (name.contains("anticipate")) return new AnticipateInterpolator();
        return new AccelerateDecelerateInterpolator();
    }
}
