package android.content.res;

import android.util.AttributeSet;
import org.xmlpull.v1.XmlPullParser;

/** A parser over compiled (binary) XML from an APK, which is also its own AttributeSet. */
public interface XmlResourceParser extends XmlPullParser, AttributeSet, AutoCloseable {
    @Override
    void close();
}
