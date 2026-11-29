package android.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** @hide Compile-time marker from AOSP sources; it has no effect here. */
@Retention(RetentionPolicy.SOURCE)
public @interface RequiresPermission { String value() default ""; String[] allOf() default {}; String[] anyOf() default {}; boolean conditional() default false; }
