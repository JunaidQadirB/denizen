package android.media.audiofx;

/** Noise suppression on a capture session: not available here (no effect engine). */
public class NoiseSuppressor extends AudioEffect {
    public static boolean isAvailable() { return AudioEffect.isEffectTypeAvailable(AudioEffect.EFFECT_TYPE_NS); }

    /** Null, as Android returns when the effect cannot be created. */
    public static NoiseSuppressor create(int audioSession) { return null; }

    private NoiseSuppressor(int audioSession) {
        super(EFFECT_TYPE_NS, EFFECT_TYPE_NS, 0, audioSession);
    }
}
