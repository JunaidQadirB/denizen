package android.util;

import org.kxml2.io.KXmlParser;
import org.kxml2.io.KXmlSerializer;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlSerializer;

/** XML helpers: kXML parsers and serializers, and the AttributeSet of a compiled-XML parser. */
public class Xml {
    public static final String FEATURE_RELAXED = "http://xmlpull.org/v1/doc/features.html#relaxed";

    private Xml() {}

    /** The encodings parse(InputStream, Encoding, ...) accepts. */
    public enum Encoding {
        US_ASCII("US-ASCII"),
        UTF_8("UTF-8"),
        UTF_16("UTF-16"),
        ISO_8859_1("ISO-8859-1");

        final String expatName;

        Encoding(String expatName) { this.expatName = expatName; }
    }

    public static Encoding findEncodingByName(String encodingName) throws java.io.UnsupportedEncodingException {
        if (encodingName == null) return Encoding.UTF_8;
        for (Encoding encoding : Encoding.values()) {
            if (encoding.expatName.equalsIgnoreCase(encodingName)) return encoding;
        }
        throw new java.io.UnsupportedEncodingException(encodingName);
    }

    public static void parse(String xml, org.xml.sax.ContentHandler contentHandler) throws org.xml.sax.SAXException {
        try {
            parse(new java.io.StringReader(xml), contentHandler);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    public static void parse(java.io.Reader in, org.xml.sax.ContentHandler contentHandler)
            throws java.io.IOException, org.xml.sax.SAXException {
        org.xml.sax.InputSource source = new org.xml.sax.InputSource(in);
        saxParse(source, contentHandler);
    }

    public static void parse(java.io.InputStream in, Encoding encoding, org.xml.sax.ContentHandler contentHandler)
            throws java.io.IOException, org.xml.sax.SAXException {
        org.xml.sax.InputSource source = new org.xml.sax.InputSource(in);
        source.setEncoding(encoding.expatName);
        saxParse(source, contentHandler);
    }

    /** SAX through the platform's parser (libcore's ExpatParser behind javax.xml.parsers). */
    private static void saxParse(org.xml.sax.InputSource source, org.xml.sax.ContentHandler handler)
            throws java.io.IOException, org.xml.sax.SAXException {
        try {
            javax.xml.parsers.SAXParserFactory f = javax.xml.parsers.SAXParserFactory.newInstance();
            f.setNamespaceAware(true);
            org.xml.sax.XMLReader reader = f.newSAXParser().getXMLReader();
            reader.setContentHandler(handler);
            reader.parse(source);
        } catch (javax.xml.parsers.ParserConfigurationException e) {
            throw new AssertionError(e);
        }
    }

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
