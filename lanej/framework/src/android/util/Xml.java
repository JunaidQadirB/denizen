package android.util;

import org.kxml2.io.KXmlParser;
import org.kxml2.io.KXmlSerializer;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlSerializer;

/** XML helpers: kXML parsers and serializers, and the AttributeSet of a compiled-XML parser. */
public class Xml {
    public static final String FEATURE_RELAXED = "http://xmlpull.org/v1/doc/features.html#relaxed";

    private Xml() {}

    public static XmlPullParser newPullParser() {
        KXmlParser p = new KXmlParser();
        try {
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        } catch (org.xmlpull.v1.XmlPullParserException e) {
            throw new AssertionError(e);
        }
        return p;
    }

    public static XmlSerializer newSerializer() { return new KXmlSerializer(); }

    /** For a parser over compiled XML (a layout), the parser itself. */
    public static AttributeSet asAttributeSet(XmlPullParser parser) {
        if (parser instanceof AttributeSet) return (AttributeSet) parser;
        throw new UnsupportedOperationException("Only compiled XML parsers are AttributeSets here");
    }
}
