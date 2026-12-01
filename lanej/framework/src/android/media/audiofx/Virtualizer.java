package android.media.audiofx;

/** Spatial virtualization. No effect engine is installed here, so constructing one throws (AudioEffect). */
public class Virtualizer extends AudioEffect {
    public static final int PARAM_STRENGTH_SUPPORTED = 0;
    public static final int PARAM_STRENGTH = 1;

    public Virtualizer(int priority, int audioSession) {
        super(EFFECT_TYPE_VIRTUALIZER, EFFECT_TYPE_VIRTUALIZER, priority, audioSession);
    }

    public boolean getStrengthSupported() { return false; }
    public void setStrength(short strength) {}
    public short getRoundedStrength() { return 0; }
    public void setParameterListener(OnParameterChangeListener listener) {}

    public interface OnParameterChangeListener {
        void onParameterChange(Virtualizer effect, int status, int param, short value);
    }
}
