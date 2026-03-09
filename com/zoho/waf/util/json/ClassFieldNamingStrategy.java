package com.zoho.waf.util.json;

import com.fasterxml.jackson.databind.PropertyNamingStrategy;
import com.fasterxml.jackson.databind.cfg.MapperConfig;
import com.fasterxml.jackson.databind.introspect.AnnotatedField;
import com.zoho.waf.util.ConverterUtil;

public class ClassFieldNamingStrategy extends PropertyNamingStrategy {
   public String nameForField(MapperConfig<?> config, AnnotatedField field, String defaultName) {
      return (String)ConverterUtil.LOWER_CAMEL_TO_LOWER_UNDERSCORE.convert(defaultName);
   }
}
