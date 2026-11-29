package android.ravenwood.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** @hide Compile-time marker from AOSP sources; it has no effect here. */
@Retention(RetentionPolicy.SOURCE)
public @interface RavenwoodThrow { String reason() default ""; String blockedBy() default ""; }
