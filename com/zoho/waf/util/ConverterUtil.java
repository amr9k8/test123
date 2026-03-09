package com.zoho.waf.util;

import com.google.common.base.CaseFormat;
import com.google.common.base.Converter;

public final class ConverterUtil {
   public static final Converter<String, String> LOWER_CAMEL_TO_LOWER_UNDERSCORE = CaseFormat.LOWER_CAMEL.converterTo(CaseFormat.LOWER_UNDERSCORE);
}
