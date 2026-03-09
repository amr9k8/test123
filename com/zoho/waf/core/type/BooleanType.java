package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.validator.ParsedObject;

public class BooleanType implements StringDefinition {
   Boolean value;

   public BooleanType(boolean bool) {
      this.value = bool;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      return null;
   }

   public Boolean getValue() {
      return this.value;
   }

   @Override
   public long getSize() {
      return (short)(this.value ? 4 : 5);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getValue() {
      return this.getValue();
   }
}
