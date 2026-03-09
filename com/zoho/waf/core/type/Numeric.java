package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.NumericDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import java.util.Map;

public class Numeric implements NumericDefinition {
   private Map<Component, ParsedObject> parsedObject;
   private TypeDefinition.TYPE type;
   private Number value;

   public Numeric(TypeDefinition.TYPE type, Number value) {
      this.value = value;
      this.type = type;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      this.parsedObject.put(component, componentValue);
   }

   public Number getValue() {
      return this.value;
   }

   @Override
   public TypeDefinition.TYPE getType() {
      return this.type;
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      return null;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getValue() {
      return this.getValue();
   }
}
