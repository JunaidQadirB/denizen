package android.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** @hide Compile-time marker from AOSP sources; it has no effect here. */
@Retention(RetentionPolicy.SOURCE)
public @interface IntDef { String[] prefix() default {}; String[] suffix() default {}; int[] value() default {}; boolean flag() default false; }
