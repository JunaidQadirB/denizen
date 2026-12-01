package android.media.audiofx;

/** Automatic gain control on a capture session: not available here (no effect engine). */
public class AutomaticGainControl extends AudioEffect {
    public static boolean isAvailable() { return AudioEffect.isEffectTypeAvailable(AudioEffect.EFFECT_TYPE_AGC); }

    /** Null, as Android returns when the effect cannot be created. */
    public static AutomaticGainControl create(int audioSession) { return null; }

    private AutomaticGainControl(int audioSession) {
        super(EFFECT_TYPE_AGC, EFFECT_TYPE_AGC, 0, audioSession);
    }
}
