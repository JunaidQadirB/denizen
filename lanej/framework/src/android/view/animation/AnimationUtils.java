package android.view.animation;

import android.content.Context;
import android.os.SystemClock;

/**
 * Loads animations and interpolators. Interpolator resources map onto the
 * framework interpolators by name; animation resources load as a no-motion
 * Animation with their listener calls (motion is not drawn yet).
 */
public class AnimationUtils {
    private AnimationUtils() {}

    public static long currentAnimationTimeMillis() { return SystemClock.uptimeMillis(); }

    public static Animation loadAnimation(Context context, int id) {
        AlphaAnimation a = new AlphaAnimation(1f, 1f);
        a.setDuration(context.getResources().getInteger(0x010e0000));  // config_shortAnimTime
        return a;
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
