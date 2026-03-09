package com.zoho.waf.core.template;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import org.json.JSONArray;

public class JSONArrayTemplateValidator extends IndexValueTemplateValidator {
   JSONArray jsonArray;

   public JSONArrayTemplateValidator(ValueRule rule, Object input) {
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

   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      if (this.jsonArray == null) {
         this.parse();
      }

      return null;
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      if (this.jsonArray == null) {
         this.parse();
      }

      return this.jsonArray.length();
   }

   @Override
   protected Object getObject(Object index) {
      return this.jsonArray.get((Integer)index);
   }
}
