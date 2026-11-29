package android.content;

import java.util.Arrays;

/** What a ClipData holds: its label and MIME types. */
public class ClipDescription {
    public static final String MIMETYPE_TEXT_PLAIN = "text/plain";
    public static final String MIMETYPE_TEXT_HTML = "text/html";
    public static final String MIMETYPE_TEXT_URILIST = "text/uri-list";
    public static final String MIMETYPE_TEXT_INTENT = "text/vnd.android.intent";
    public static final String MIMETYPE_UNKNOWN = "application/octet-stream";

    private final CharSequence mLabel;
    private final String[] mMimeTypes;

    public ClipDescription(CharSequence label, String[] mimeTypes) {
        if (mimeTypes == null) throw new NullPointerException("mimeTypes is null");
        mLabel = label;
        mMimeTypes = mimeTypes.clone();
    }

    public ClipDescription(ClipDescription o) { this(o.mLabel, o.mMimeTypes); }

    public CharSequence getLabel() { return mLabel; }
    public int getMimeTypeCount() { return mMimeTypes.length; }
    public String getMimeType(int index) { return mMimeTypes[index]; }

    public boolean hasMimeType(String mimeType) {
        for (String m : mMimeTypes) {
            if (compareMimeTypes(m, mimeType)) return true;
        }
        return false;
    }

    public String[] filterMimeTypes(String mimeType) {
        return Arrays.stream(mMimeTypes).filter(m -> compareMimeTypes(m, mimeType)).toArray(String[]::new);
    }

    /** concreteType matches desiredType, which may use wildcards ("text/*", "*&#47;*"). */
    public static boolean compareMimeTypes(String concreteType, String desiredType) {
        if (concreteType == null || desiredType == null) return false;
        if (desiredType.equals("*/*") || desiredType.equals(concreteType)) return true;
        if (desiredType.endsWith("/*")) {
            String prefix = desiredType.substring(0, desiredType.length() - 1);
            return concreteType.startsWith(prefix);
        }
        return false;
    }
}
