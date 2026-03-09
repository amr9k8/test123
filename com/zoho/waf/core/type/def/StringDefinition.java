package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.ReferenceFormat;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public interface StringDefinition extends TypeDefinition {
   Map<String, Property> PROPERTIES = Collections.emptyMap();
   Map<Integer, Component> COMPS = new HashMap<>();

   @Override
   default Map<String, Property> getProperties() {
      return PROPERTIES;
   }

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPS;
   }

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.STRING;
   }

   Object getValue();

   default long getSize() {
      return -1L;
   }

   @Override
   default Object getProperty(Property property) {
      return null;
   }

   default Object getCustomComponent(String key) {
      return null;
   }

   static Map<Integer, Component> listToMap(Component[]... componentsArray) {
      Map<Integer, Component> componentsMap = new HashMap<>();

      for (Component[] components : componentsArray) {
         for (Component component : components) {
            componentsMap.put(component.getIndex(), component);
         }
      }

      return componentsMap;
   }

   public static enum STRING_REFERENCE_FORMAT implements ReferenceFormat {
      STRING,
      LIST,
      REGEX,
      BOOLEAN,
      TEMPLATE;

      @Override
      public String getFormat() {
         return this.name();
      }

      // $VF: synthetic method
      private static StringDefinition.STRING_REFERENCE_FORMAT[] $values() {
         return new StringDefinition.STRING_REFERENCE_FORMAT[]{STRING, LIST, REGEX, BOOLEAN, TEMPLATE};
      }
   }
}
