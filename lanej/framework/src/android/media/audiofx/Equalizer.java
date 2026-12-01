package android.media.audiofx;

/** A graphic equalizer. No effect engine is installed here, so constructing one throws (AudioEffect). */
public class Equalizer extends AudioEffect {
    public static final int PARAM_NUM_BANDS = 0;
    public static final int PARAM_LEVEL_RANGE = 1;
    public static final int PARAM_BAND_LEVEL = 2;
    public static final int PARAM_CENTER_FREQ = 3;
    public static final int PARAM_BAND_FREQ_RANGE = 4;
    public static final int PARAM_GET_BAND = 5;
    public static final int PARAM_CURRENT_PRESET = 6;
    public static final int PARAM_GET_NUM_OF_PRESETS = 7;
    public static final int PARAM_GET_PRESET_NAME = 8;
    public static final int PARAM_STRING_SIZE_MAX = 32;

    public Equalizer(int priority, int audioSession) {
        super(EFFECT_TYPE_EQUALIZER, EFFECT_TYPE_EQUALIZER, priority, audioSession);
    }

    public short getNumberOfBands() { return 0; }
    public short[] getBandLevelRange() { return new short[] {0, 0}; }
    public void setBandLevel(short band, short level) {}
    public short getBandLevel(short band) { return 0; }
    public int getCenterFreq(short band) { return 0; }
    public int[] getBandFreqRange(short band) { return new int[] {0, 0}; }
    public short getBand(int frequency) { return -1; }
    public short getCurrentPreset() { return -1; }
    public void usePreset(short preset) {}
    public short getNumberOfPresets() { return 0; }
    public String getPresetName(short preset) { return ""; }
    public void setParameterListener(OnParameterChangeListener listener) {}
    public Settings getProperties() { return new Settings(); }
    public void setProperties(Settings settings) {}

    public interface OnParameterChangeListener {
        void onParameterChange(Equalizer effect, int status, int param1, int param2, int value);
    }

    /** An equalizer's state, as a string Android can round-trip. */
    public static class Settings {
        public short curPreset;
        public short numBands = 0;
        public short[] bandLevels = null;

        public Settings() {}

        public Settings(String settings) {
            java.util.StringTokenizer st = new java.util.StringTokenizer(settings, "=;");
            if (st.countTokens() < 5) throw new IllegalArgumentException("settings: " + settings);
            String key = st.nextToken();
            if (!key.equals("Equalizer")) throw new IllegalArgumentException("invalid settings for Equalizer: " + key);
            st.nextToken();
            st.nextToken();
            curPreset = Short.parseShort(st.nextToken());
            st.nextToken();
            numBands = Short.parseShort(st.nextToken());
            bandLevels = new short[numBands];
            for (int i = 0; i < numBands && st.hasMoreTokens(); i++) {
                st.nextToken();
                bandLevels[i] = Short.parseShort(st.nextToken());
            }
        }

        @Override
        public String toString() {
            StringBuilder s = new StringBuilder("Equalizer;curPreset=").append(curPreset).append(";numBands=").append(numBands);
            for (int i = 0; i < numBands; i++) s.append(";band").append(i + 1).append("Level=").append(bandLevels[i]);
            return s.toString();
        }
    }
}
