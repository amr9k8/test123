package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.IndexValuePairDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import java.util.HashMap;
import java.util.Map;

public class IndexValuePair implements IndexValuePairDefinition {
   private Map<Component, ParsedObject> parsedObject;
   private int index;
   private Object value;

   public IndexValuePair(int index, Object value) {
      this.index = index;
      this.value = value;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (this.parsedObject == null) {
         this.parsedObject = new HashMap<>();
      }

      this.parsedObject.put(component, componentValue);
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT) {
         IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT keyValuePairComponent = (IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT)component;
         Object parsedObj = null;
         switch (keyValuePairComponent) {
            case INDEX:
               parsedObj = this.index;
               break;
            case VALUE:
               parsedObj = this.value;
         }

         return new ParsedObject(parsedObj);
      } else {
         return null;
      }
   }

   @Override
   public int getIndex() {
      return this.index;
   }

   @Override
   public Object getValue() {
      return this.value;
   }
}
