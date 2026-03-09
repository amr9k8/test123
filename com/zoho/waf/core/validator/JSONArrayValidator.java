package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.CollectionInputRule;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import org.json.JSONArray;

public class JSONArrayValidator extends ArrayValidator {
   JSONArray jsonArray;

   public JSONArrayValidator(CollectionInputRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof JSONArray) {
         this.jsonArray = (JSONArray)this.input;
      } else if (this.input instanceof String) {
         try {
            this.jsonArray = JSONFactory.library().desJSONArray((String)this.input);
         } catch (IOException var2) {
            throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED, var2);
         }
      }
   }

   public JSONArray getJSONArray() throws ParseException {
      if (this.jsonArray == null) {
         this.parse();
      }

      return this.jsonArray;
   }

   @Override
   protected Object getParsedObject() throws ParseException {
      return this.getJSONArray();
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      return this.getJSONArray().length();
   }

   @Override
   protected Object getObject(Integer index) {
      return this.jsonArray.get(index);
   }
}
