package android.text.method;

/** Shows newlines as spaces. */
public class SingleLineTransformationMethod extends ReplacementTransformationMethod {
    private static final SingleLineTransformationMethod INSTANCE = new SingleLineTransformationMethod();
    private static final char[] ORIGINAL = {'\n', '\r'};
    private static final char[] REPLACEMENT = {' ', '﻿'};

    public static SingleLineTransformationMethod getInstance() { return INSTANCE; }
    @Override protected char[] getOriginal() { return ORIGINAL; }
    @Override protected char[] getReplacement() { return REPLACEMENT; }
}
