package com.zoho.waf.core.template;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.TypeDefinition;
import java.io.IOException;
import java.io.StringReader;
import java.util.Properties;
import java.util.Set;

public class PropertiesTemplateValidator extends KeyValueTemplateValidator {
   private Properties properties;

   public PropertiesTemplateValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      try {
         if (this.input instanceof String) {
            this.properties = new Properties();
            this.properties.load(new StringReader((String)this.input));
         }
      } catch (IOException var2) {
         throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED).setCause(var2);
      }
   }

   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      if (this.properties == null) {
         this.parse();
      }

      return null;
   }

   @Override
   protected Set<String> getKeys() {
      return this.properties.stringPropertyNames();
   }

   @Override
   protected Object getObject(Object key) {
      return this.properties.getProperty((String)key);
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      if (this.properties == null) {
         this.parse();
      }

      return this.properties.size();
   }
}
