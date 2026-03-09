package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.KeyValuePairDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import java.util.HashMap;
import java.util.Map;

public class KeyValuePair implements KeyValuePairDefinition {
   private Map<Component, ParsedObject> parsedObject;
   private Object key;
   private Object value;

   public KeyValuePair(Object key, Object value) {
      this.key = key;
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
      if (component instanceof KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT) {
         KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT keyValuePairComponent = (KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT)component;
         Object parsedObj = null;
         switch (keyValuePairComponent) {
            case KEY:
               parsedObj = this.key;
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
   public Object getKey() {
      return this.key;
   }

   @Override
   public Object getValue() {
      return this.value;
   }
}
