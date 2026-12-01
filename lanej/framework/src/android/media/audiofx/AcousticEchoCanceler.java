package android.media.audiofx;

/** Echo cancellation on a capture session: not available here (no effect engine). */
public class AcousticEchoCanceler extends AudioEffect {
    public static boolean isAvailable() { return AudioEffect.isEffectTypeAvailable(AudioEffect.EFFECT_TYPE_AEC); }

    /** Null, as Android returns when the effect cannot be created. */
    public static AcousticEchoCanceler create(int audioSession) { return null; }

    private AcousticEchoCanceler(int audioSession) {
        super(EFFECT_TYPE_AEC, EFFECT_TYPE_AEC, 0, audioSession);
    }
}
