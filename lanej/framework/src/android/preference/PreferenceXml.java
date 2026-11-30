package android.preference;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.net.Uri;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import java.io.IOException;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/**
 * The XML pieces of preference and header resources that Android parses in
 * Intent.parseIntent and Resources.parseBundleExtra: an &lt;intent&gt; with
 * its &lt;category&gt; and &lt;extra&gt; children, and an &lt;extra&gt;.
 */
final class PreferenceXml {
    private static final int[] INTENT_ATTRS = View.sorted(Attrs.action, Attrs.data, Attrs.mimeType,
            Attrs.targetPackage, Attrs.targetClass);
    private static final int[] NAME_VALUE_ATTRS = View.sorted(Attrs.name, Attrs.value);

    private PreferenceXml() {}

    /** Reads the &lt;intent&gt; the parser is on, children included; the parser ends on its end tag. */
    static Intent parseIntent(Context context, XmlPullParser parser, AttributeSet attrs)
            throws XmlPullParserException, IOException {
        TypedArray a = context.obtainStyledAttributes(attrs, INTENT_ATTRS);
        Intent intent = new Intent();
        String action = a.getStringAttr(Attrs.action);
        if (action != null) intent.setAction(action);
        String data = a.getStringAttr(Attrs.data);
        String type = a.getStringAttr(Attrs.mimeType);
        if (data != null || type != null) intent.setDataAndType(data != null ? Uri.parse(data) : null, type);
        String packageName = a.getStringAttr(Attrs.targetPackage);
        String className = a.getStringAttr(Attrs.targetClass);
        if (packageName != null && className != null) {
            intent.setComponent(new ComponentName(packageName, className));
        }
        a.recycle();

        int depth = parser.getDepth();
        int t;
        while ((t = parser.next()) != XmlPullParser.END_DOCUMENT
                && (t != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            if (t != XmlPullParser.START_TAG) continue;
            String tag = parser.getName();
            if ("category".equals(tag)) {
                TypedArray c = context.obtainStyledAttributes(attrs, NAME_VALUE_ATTRS);
                String category = c.getStringAttr(Attrs.name);
                c.recycle();
                if (category != null) intent.addCategory(category);
            } else if ("extra".equals(tag)) {
                Bundle extras = new Bundle();
                parseExtra(context, attrs, extras);
                intent.putExtras(extras);
            }
            skipCurrentTag(parser);
        }
        return intent;
    }

    /** Adds the android:name / android:value pair of an &lt;extra&gt; element to extras. */
    static void parseExtra(Context context, AttributeSet attrs, Bundle extras) throws XmlPullParserException {
        TypedArray a = context.obtainStyledAttributes(attrs, NAME_VALUE_ATTRS);
        try {
            String name = a.getStringAttr(Attrs.name);
            if (name == null) {
                throw new XmlPullParserException("<extra> requires an android:name attribute at "
                        + attrs.getPositionDescription());
            }
            TypedValue v = a.peekValue(a.indexOfAttr(Attrs.value));
            if (v == null) {
                throw new XmlPullParserException("<extra> requires an android:value attribute at "
                        + attrs.getPositionDescription());
            }
            if (v.type == TypedValue.TYPE_STRING) {
                extras.putCharSequence(name, a.getTextAttr(Attrs.value));
            } else if (v.type == TypedValue.TYPE_INT_BOOLEAN) {
                extras.putBoolean(name, v.data != 0);
            } else if (v.type >= TypedValue.TYPE_FIRST_INT && v.type <= TypedValue.TYPE_LAST_INT) {
                extras.putInt(name, v.data);
            } else if (v.type == TypedValue.TYPE_FLOAT) {
                extras.putFloat(name, Float.intBitsToFloat(v.data));
            } else {
                throw new XmlPullParserException("<extra> only supports string, integer, float, color, and"
                        + " boolean at " + attrs.getPositionDescription());
            }
        } finally {
            a.recycle();
        }
    }

    /** Moves the parser to the end tag of the element it is on. */
    static void skipCurrentTag(XmlPullParser parser) throws XmlPullParserException, IOException {
        int depth = parser.getDepth();
        int t;
        while ((t = parser.next()) != XmlPullParser.END_DOCUMENT
                && (t != XmlPullParser.END_TAG || parser.getDepth() > depth)) {
            // Skip the element's content.
        }
    }
}
