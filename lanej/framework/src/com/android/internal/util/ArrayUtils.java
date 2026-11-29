package com.android.internal.util;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;

/** @hide The ArrayUtils members AOSP code copied into this framework uses. */
public class ArrayUtils {
    private ArrayUtils() {}

    public static boolean isEmpty(Collection<?> array) { return array == null || array.isEmpty(); }
    public static boolean isEmpty(Map<?, ?> map) { return map == null || map.isEmpty(); }
    public static <T> boolean isEmpty(T[] array) { return array == null || array.length == 0; }
    public static boolean isEmpty(int[] array) { return array == null || array.length == 0; }
    public static boolean isEmpty(long[] array) { return array == null || array.length == 0; }
    public static boolean isEmpty(byte[] array) { return array == null || array.length == 0; }
    public static boolean isEmpty(boolean[] array) { return array == null || array.length == 0; }

    /** Arrays.deepToString for any array; String.valueOf for anything else. */
    public static String deepToString(Object value) {
        if (value != null && value instanceof Object[]) return Arrays.deepToString((Object[]) value);
        if (value instanceof int[]) return Arrays.toString((int[]) value);
        if (value instanceof long[]) return Arrays.toString((long[]) value);
        if (value instanceof byte[]) return Arrays.toString((byte[]) value);
        if (value instanceof float[]) return Arrays.toString((float[]) value);
        if (value instanceof double[]) return Arrays.toString((double[]) value);
        if (value instanceof boolean[]) return Arrays.toString((boolean[]) value);
        if (value instanceof char[]) return Arrays.toString((char[]) value);
        if (value instanceof short[]) return Arrays.toString((short[]) value);
        return String.valueOf(value);
    }
}
