package android.util;

/** The attributes of one XML element, as Android's AttributeSet (compiled XML only). */
public interface AttributeSet {
    int getAttributeCount();
    String getAttributeName(int index);
    String getAttributeValue(int index);
    String getAttributeValue(String namespace, String name);
    int getAttributeNameResource(int index);
    int getAttributeResourceValue(int index, int defaultValue);
    int getAttributeResourceValue(String namespace, String attribute, int defaultValue);
    int getAttributeIntValue(int index, int defaultValue);
    int getAttributeIntValue(String namespace, String attribute, int defaultValue);
    int getAttributeUnsignedIntValue(int index, int defaultValue);
    boolean getAttributeBooleanValue(int index, boolean defaultValue);
    boolean getAttributeBooleanValue(String namespace, String attribute, boolean defaultValue);
    float getAttributeFloatValue(int index, float defaultValue);
    float getAttributeFloatValue(String namespace, String attribute, float defaultValue);
    String getIdAttribute();
    String getClassAttribute();
    int getIdAttributeResourceValue(int defaultValue);
    int getStyleAttribute();
    String getPositionDescription();
}
