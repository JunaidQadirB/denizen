package com.android.internal.annotations;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** @hide Compile-time marker from AOSP sources; it has no effect here. */
@Retention(RetentionPolicy.SOURCE)
public @interface VisibleForTesting { Visibility visibility() default Visibility.PRIVATE; enum Visibility { PROTECTED, PACKAGE, PRIVATE } }
