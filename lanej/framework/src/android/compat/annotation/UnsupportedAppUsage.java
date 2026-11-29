package android.compat.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** @hide Compile-time marker from AOSP sources; it has no effect here. */
@Retention(RetentionPolicy.SOURCE)
public @interface UnsupportedAppUsage { String expectedSignature() default ""; String implicitMember() default ""; int maxTargetSdk() default Integer.MAX_VALUE; long trackingBug() default 0; String publicAlternatives() default ""; String overrideSourcePosition() default ""; }
