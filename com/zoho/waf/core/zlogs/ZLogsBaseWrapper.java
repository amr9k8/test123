package com.zoho.waf.core.zlogs;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.ZLogsBaseDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import java.util.HashMap;
import java.util.Map;

public class ZLogsBaseWrapper implements ZLogsBaseDefinition {
   private Map<Component, ParsedObject> parsedObjects = new HashMap<>();
   private String logType = null;
   private Map<String, String> customFields = null;

   @Override
   public String getLogType() {
      return this.logType;
   }

   @Override
   public Map<String, String> getCustomeFields() {
      return this.customFields;
   }

   @Override
   public Object getValue() {
      return null;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      this.parsedObjects.put(component, componentValue);
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT) {
         ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT requestComponent = (ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT)component;
         ParsedObject parsedObject = this.parsedObjects.get(requestComponent);
         if (parsedObject == null) {
            Object value = null;
            switch (requestComponent) {
               case LOG_TYPE:
                  value = this.getLogType();
               case CUSTOM:
                  value = this.getCustomeFields();
               default:
                  parsedObject = new ParsedObject(value);
                  this.parsedObjects.put(requestComponent, parsedObject);
            }
         }

         return parsedObject;
      } else {
         return null;
      }
   }
}
