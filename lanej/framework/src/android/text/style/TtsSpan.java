package android.text.style;

import android.os.PersistableBundle;

/** How a range should be spoken by text-to-speech. Kept for accessibility; no effect on drawing. */
public class TtsSpan {
    public static final String TYPE_TEXT = "android.type.text";
    public static final String TYPE_VERBATIM = "android.type.verbatim";
    public static final String ARG_TEXT = "android.arg.text";
    public static final String ARG_VERBATIM = "android.arg.verbatim";

    private final String mType;
    private final PersistableBundle mArgs;

    public TtsSpan(String type, PersistableBundle args) {
        mType = type;
        mArgs = args == null ? new PersistableBundle() : args;
    }

    public String getType() { return mType; }
    public PersistableBundle getArgs() { return mArgs; }

    /** Builds a TtsSpan of a type with string arguments. */
    public static class Builder<C extends Builder<?>> {
        private final String mType;
        private final PersistableBundle mArgs = new PersistableBundle();

        public Builder(String type) { mType = type; }

        @SuppressWarnings("unchecked")
        public C setStringArgument(String arg, String value) {
            mArgs.putString(arg, value);
            return (C) this;
        }

        public TtsSpan build() { return new TtsSpan(mType, mArgs); }
    }

    /** Speaks the text as written, character by character where needed. */
    public static class VerbatimBuilder extends Builder<VerbatimBuilder> {
        public VerbatimBuilder() { super(TYPE_VERBATIM); }
        public VerbatimBuilder(String verbatim) {
            this();
            setVerbatim(verbatim);
        }
        public VerbatimBuilder setVerbatim(String verbatim) { return setStringArgument(ARG_VERBATIM, verbatim); }
    }
}
