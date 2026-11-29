package android.animation;

/** Interpolates ARGB colors channel by channel (in linear light, as Android does). */
public class ArgbEvaluator implements TypeEvaluator {
    private static final ArgbEvaluator INSTANCE = new ArgbEvaluator();

    public static ArgbEvaluator getInstance() { return INSTANCE; }

    @Override
    public Object evaluate(float fraction, Object startValue, Object endValue) {
        int s = (Integer) startValue;
        int e = (Integer) endValue;
        float sa = ((s >> 24) & 0xff) / 255f, sr = lin(((s >> 16) & 0xff) / 255f), sg = lin(((s >> 8) & 0xff) / 255f), sb = lin((s & 0xff) / 255f);
        float ea = ((e >> 24) & 0xff) / 255f, er = lin(((e >> 16) & 0xff) / 255f), eg = lin(((e >> 8) & 0xff) / 255f), eb = lin((e & 0xff) / 255f);
        float a = sa + fraction * (ea - sa);
        float r = gamma(sr + fraction * (er - sr));
        float g = gamma(sg + fraction * (eg - sg));
        float b = gamma(sb + fraction * (eb - sb));
        return Math.round(a * 255) << 24 | Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }

    private static float lin(float c) { return (float) Math.pow(c, 2.2); }
    private static float gamma(float c) { return (float) Math.pow(c, 1.0 / 2.2); }
}
