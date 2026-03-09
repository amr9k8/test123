package com.manageengine.ads.fw.common.api.rest.annotation;

import java.lang.annotation.Annotation;
import javax.servlet.http.HttpServletRequest;

public interface RestAnnotationResolver {
   Object getParameterValue(HttpServletRequest var1, Annotation var2, Class<?> var3);
}
