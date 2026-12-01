package android.media.audiofx;

/** Bass boost. No effect engine is installed here, so constructing one throws (AudioEffect). */
public class BassBoost extends AudioEffect {
    public static final int PARAM_STRENGTH_SUPPORTED = 0;
    public static final int PARAM_STRENGTH = 1;

    public BassBoost(int priority, int audioSession) {
        super(EFFECT_TYPE_BASS_BOOST, EFFECT_TYPE_BASS_BOOST, priority, audioSession);
    }

    public boolean getStrengthSupported() { return false; }
    public void setStrength(short strength) {}
    public short getRoundedStrength() { return 0; }
    public void setParameterListener(OnParameterChangeListener listener) {}

    public interface OnParameterChangeListener {
        void onParameterChange(BassBoost effect, int status, int param, short value);
    }
}
