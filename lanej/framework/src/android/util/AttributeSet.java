package android.util;

/** The attributes of one XML element (a subset of Android's interface). */
public interface AttributeSet {
    int getAttributeCount();
    String getAttributeName(int index);
    String getAttributeValue(int index);
    String getAttributeValue(String namespace, String name);
    int getAttributeNameResource(int index);
    int getAttributeResourceValue(int index, int defaultValue);
    int getAttributeIntValue(int index, int defaultValue);
    String getIdAttribute();
    int getIdAttributeResourceValue(int defaultValue);
    String getPositionDescription();
}
