package com.manageengine.ads.fw.common.api.rest.annotation;

import com.manageengine.ads.fw.common.table.bean.ADSPagination;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface Pagination {
   ADSPagination.PaginationType value() default ADSPagination.PaginationType.OFFSET;

   int maxLimit() default 200;

   int defaultLimit() default -1;
}
