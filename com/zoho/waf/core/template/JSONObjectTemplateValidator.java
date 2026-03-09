package com.zoho.waf.core.template;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import java.util.Set;
import org.json.JSONObject;

public class JSONObjectTemplateValidator extends KeyValueTemplateValidator {
   JSONObject jsonObject;

   public JSONObjectTemplateValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected Set<String> getKeys() {
      return this.jsonObject.keySet();
   }

   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      if (this.jsonObject == null) {
         this.parse();
      }

      return null;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof JSONObject) {
         this.jsonObject = (JSONObject)this.input;
      } else if (this.input instanceof String) {
         try {
            this.jsonObject = JSONFactory.library().desJSONObject((String)this.input);
         } catch (IOException var2) {
            throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED, var2);
         }
      }
   }

   @Override
   protected Object getObject(Object key) {
      return this.jsonObject.get((String)key);
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      if (this.jsonObject == null) {
         this.parse();
      }

      return this.jsonObject.length();
   }
}
