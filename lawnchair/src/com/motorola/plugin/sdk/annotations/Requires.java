package com.motorola.plugin.sdk.annotations;

import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

@Retention(RetentionPolicy.RUNTIME)
@Repeatable(Requirements.class)
public @interface Requires {
    Class<?> target();
    int version();
}
