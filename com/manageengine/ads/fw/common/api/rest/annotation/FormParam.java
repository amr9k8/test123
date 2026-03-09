package com.manageengine.ads.fw.common.api.rest.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface FormParam {
   FormParam.Type type() default FormParam.Type.TEXT;

   String name();

   public static enum Type {
      FILE,
      FILE_NAME,
      FILE_SIZE,
      TEXT;
   }
}
