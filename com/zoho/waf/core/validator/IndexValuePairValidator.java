package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.IndexValuePair;
import com.zoho.waf.core.type.def.IndexValuePairDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import java.util.Map.Entry;

public class IndexValuePairValidator extends ValueValidator {
   private IndexValuePairDefinition indexValuePairDef;

   public IndexValuePairValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof IndexValuePairDefinition) {
         this.indexValuePairDef = (IndexValuePairDefinition)this.input;
      } else if (this.input instanceof Entry) {
         Entry<Integer, Object> entry = (Entry<Integer, Object>)this.input;
         this.indexValuePairDef = new IndexValuePair(entry.getKey(), entry.getValue());
      }
   }

   public IndexValuePairDefinition getParsedObject() throws ParseException {
      if (this.indexValuePairDef == null) {
         this.parse();
      }

      return this.indexValuePairDef;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
