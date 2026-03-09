package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.validator.ParsedObject;

public class CharacterType implements StringDefinition {
   Character value;

   public CharacterType(Character character) {
      this.value = character;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      return null;
   }

   public Character getValue() {
      return this.value;
   }

   @Override
   public long getSize() {
      return 1L;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getValue() {
      return this.getValue();
   }
}
