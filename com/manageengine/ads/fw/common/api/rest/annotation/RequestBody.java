package com.manageengine.ads.fw.common.api.rest.annotation;

import com.manageengine.ads.fw.common.api.rest.ADSRestConstants;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface RequestBody {
   ADSRestConstants.ContentType contentType();
}
