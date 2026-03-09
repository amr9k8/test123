package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import java.util.Map;

public class Value implements StringDefinition {
   private Map<Component, ParsedObject> parsedObject;
   private String value;

   public Value(String value) {
      this.value = value;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      this.parsedObject.put(component, componentValue);
   }

   @Override
   public Object getValue() {
      return this.value;
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      return null;
   }

   @Override
   public long getSize() {
      return this.value.length();
   }
}
