package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.KeyValuePair;
import com.zoho.waf.core.type.def.KeyValuePairDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import java.util.Map.Entry;

public class KeyValuePairValidator extends ValueValidator {
   private KeyValuePairDefinition keyValuePairDef;

   public KeyValuePairValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof KeyValuePairDefinition) {
         this.keyValuePairDef = (KeyValuePairDefinition)this.input;
      } else if (this.input instanceof Entry) {
         Entry<Object, Object> entry = (Entry<Object, Object>)this.input;
         this.keyValuePairDef = new KeyValuePair(entry.getKey(), entry.getValue());
      }
   }

   public KeyValuePairDefinition getParsedObject() throws ParseException {
      if (this.keyValuePairDef == null) {
         this.parse();
      }

      return this.keyValuePairDef;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
