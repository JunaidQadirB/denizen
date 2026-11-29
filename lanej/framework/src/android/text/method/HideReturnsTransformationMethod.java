package android.text.method;

/** Shows carriage returns as nothing (the "show password" state). */
public class HideReturnsTransformationMethod extends ReplacementTransformationMethod {
    private static final HideReturnsTransformationMethod INSTANCE = new HideReturnsTransformationMethod();

    public static HideReturnsTransformationMethod getInstance() { return INSTANCE; }
    @Override protected char[] getOriginal() { return new char[] {'\r'}; }
    @Override protected char[] getReplacement() { return new char[] {'﻿'}; }
}
