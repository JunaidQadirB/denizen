package android.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** @hide Compile-time marker from AOSP sources; it has no effect here. */
@Retention(RetentionPolicy.SOURCE)
public @interface IntRange { long from() default Long.MIN_VALUE; long to() default Long.MAX_VALUE; }
