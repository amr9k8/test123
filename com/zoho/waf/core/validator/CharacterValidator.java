package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.CharacterType;
import com.zoho.waf.core.type.def.TypeDefinition;

public class CharacterValidator extends ValueValidator {
   private CharacterType character;

   public CharacterValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof String && this.input.toString().length() == 1) {
         this.character = new CharacterType(this.input.toString().charAt(0));
      }
   }

   public CharacterType getParsedObject() throws ParseException {
      return this.character;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
