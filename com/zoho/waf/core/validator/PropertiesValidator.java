package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.CollectionInputRule;
import java.io.IOException;
import java.io.StringReader;
import java.util.Properties;
import java.util.Set;

public class PropertiesValidator extends MapValidator {
   private Properties properties;

   public PropertiesValidator(CollectionInputRule rule, Object input) {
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
   protected Object getParsedObject() throws ParseException {
      return this.getProperties();
   }

   public Properties getProperties() throws ParseException {
      if (this.properties == null) {
         this.parse();
      }

      return this.properties;
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      return this.getProperties().size();
   }

   @Override
   protected Set<?> getKeys() {
      return this.properties.stringPropertyNames();
   }

   @Override
   protected Object getObject(Object key) {
      return this.properties.getProperty((String)key);
   }
}
