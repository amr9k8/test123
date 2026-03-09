package com.adventnet.iam.security;

import com.adventnet.iam.parser.Parser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public class PropertiesValidator extends DataFormatValidator {
   Properties parsedProperties = null;
   Properties validatedProperties = null;

   Properties parseAndValidatePropertiesFormat(String paramName, String parameterValue, TemplateRule templateRule, boolean allowEmptyValue) throws IOException {
      this.validatedProperties = new Properties();
      this.parsedProperties = Parser.parseProperties(parameterValue);
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      templateRule.validateDataFormat(request, this);
      return this.validatedProperties;
   }

   @Override
   List<String> getKeySet() {
      return new ArrayList<>(this.parsedProperties.stringPropertyNames());
   }

   @Override
   String get(String key) {
      return (String)this.parsedProperties.get(key);
   }

   @Override
   void set(String key, String value) {
      this.validatedProperties.put(key, value);
   }

   @Override
   boolean hasValidated(String key) {
      return this.validatedProperties.containsKey(key);
   }

   @Override
   ZSecConstants.DataType getDataFormatType() {
      return ZSecConstants.DataType.Property;
   }

   public Properties getProperties() {
      return this.validatedProperties;
   }
}
