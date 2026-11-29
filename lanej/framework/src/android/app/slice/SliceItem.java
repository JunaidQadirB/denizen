package android.app.slice;

import java.util.List;

/** One piece of a slice: text, an icon, an action or a nested slice. */
public final class SliceItem {
    public static final String FORMAT_SLICE = "slice";
    public static final String FORMAT_TEXT = "text";
    public static final String FORMAT_IMAGE = "image";
    public static final String FORMAT_ACTION = "action";

    private final String mFormat;
    private final String mSubType;
    private final Object mObject;
    private final List<String> mHints;

    SliceItem(Object obj, String format, String subType, List<String> hints) {
        mObject = obj;
        mFormat = format;
        mSubType = subType;
        mHints = hints;
    }

    public String getFormat() { return mFormat; }
    public String getSubType() { return mSubType; }
    public List<String> getHints() { return mHints; }
    public CharSequence getText() { return mObject instanceof CharSequence ? (CharSequence) mObject : null; }
    public Slice getSlice() { return mObject instanceof Slice ? (Slice) mObject : null; }
}
