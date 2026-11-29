package android.os;

/** A vibration: a one-shot of some length or a waveform of on/off timings. */
public abstract class VibrationEffect {
    public static final int DEFAULT_AMPLITUDE = -1;
    public static final int EFFECT_CLICK = 0;
    public static final int EFFECT_DOUBLE_CLICK = 1;
    public static final int EFFECT_TICK = 2;
    public static final int EFFECT_HEAVY_CLICK = 5;

    VibrationEffect() {}

    public static VibrationEffect createOneShot(long milliseconds, int amplitude) {
        if (milliseconds <= 0) throw new IllegalArgumentException("duration must be positive");
        if (amplitude != DEFAULT_AMPLITUDE && (amplitude < 1 || amplitude > 255)) {
            throw new IllegalArgumentException("amplitude must be DEFAULT_AMPLITUDE or 1..255");
        }
        return new Waveform(new long[] {milliseconds}, -1);
    }

    public static VibrationEffect createWaveform(long[] timings, int repeat) {
        if (timings == null || timings.length == 0) throw new IllegalArgumentException("no timings");
        if (repeat < -1 || repeat >= timings.length) throw new IllegalArgumentException("repeat out of range");
        return new Waveform(timings.clone(), repeat);
    }

    public static VibrationEffect createWaveform(long[] timings, int[] amplitudes, int repeat) {
        if (amplitudes == null || amplitudes.length != timings.length) {
            throw new IllegalArgumentException("timings and amplitudes differ in length");
        }
        return createWaveform(timings, repeat);
    }

    public static VibrationEffect createPredefined(int effectId) {
        return new Waveform(new long[] {20}, -1);
    }

    /** Total length in ms, or Long.MAX_VALUE for a repeating waveform. */
    public abstract long getDuration();

    private static final class Waveform extends VibrationEffect {
        private final long[] timings;
        private final int repeat;

        Waveform(long[] timings, int repeat) {
            this.timings = timings;
            this.repeat = repeat;
        }

        @Override
        public long getDuration() {
            if (repeat >= 0) return Long.MAX_VALUE;
            long total = 0;
            for (long t : timings) total += t;
            return total;
        }
    }
}
