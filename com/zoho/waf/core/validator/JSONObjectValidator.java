package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.CollectionInputRule;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import java.util.Set;
import org.json.JSONObject;

public class JSONObjectValidator extends MapValidator {
   JSONObject jsonObject;

   public JSONObjectValidator(CollectionInputRule rule, Object input) {
      super(rule, input);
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
   protected Object getParsedObject() throws ParseException {
      return this.getJSONObject();
   }

   public JSONObject getJSONObject() throws ParseException {
      if (this.jsonObject == null) {
         this.parse();
      }

      return this.jsonObject;
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      return this.getJSONObject().length();
   }

   @Override
   protected Set<?> getKeys() {
      return this.jsonObject.keySet();
   }

   @Override
   protected Object getObject(Object key) {
      return this.jsonObject.get((String)key);
   }
}
