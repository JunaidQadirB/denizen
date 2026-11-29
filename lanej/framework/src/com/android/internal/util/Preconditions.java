package com.android.internal.util;

/** @hide The Preconditions members AOSP code copied into this framework uses. */
public class Preconditions {
    private Preconditions() {}

    public static void checkArgument(boolean expression) {
        if (!expression) throw new IllegalArgumentException();
    }

    public static void checkArgument(boolean expression, Object errorMessage) {
        if (!expression) throw new IllegalArgumentException(String.valueOf(errorMessage));
    }

    public static void checkArgument(boolean expression, String messageTemplate, Object... messageArgs) {
        if (!expression) throw new IllegalArgumentException(String.format(messageTemplate, messageArgs));
    }

    public static <T> T checkNotNull(T reference) {
        if (reference == null) throw new NullPointerException();
        return reference;
    }

    public static <T> T checkNotNull(T reference, Object errorMessage) {
        if (reference == null) throw new NullPointerException(String.valueOf(errorMessage));
        return reference;
    }

    public static void checkState(boolean expression) {
        if (!expression) throw new IllegalStateException();
    }

    public static void checkState(boolean expression, String message) {
        if (!expression) throw new IllegalStateException(message);
    }

    public static int checkArgumentNonnegative(int value) {
        if (value < 0) throw new IllegalArgumentException();
        return value;
    }

    public static int checkArgumentNonnegative(int value, String errorMessage) {
        if (value < 0) throw new IllegalArgumentException(errorMessage);
        return value;
    }

    public static long checkArgumentNonnegative(long value) {
        if (value < 0) throw new IllegalArgumentException();
        return value;
    }

    public static long checkArgumentNonnegative(long value, String errorMessage) {
        if (value < 0) throw new IllegalArgumentException(errorMessage);
        return value;
    }

    public static int checkArgumentInRange(int value, int lower, int upper, String valueName) {
        if (value < lower || value > upper) {
            throw new IllegalArgumentException(String.format("%s is out of range of [%d, %d] (too %s)",
                    valueName, lower, upper, value < lower ? "low" : "high"));
        }
        return value;
    }
}
