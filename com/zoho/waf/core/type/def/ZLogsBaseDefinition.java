package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import java.util.HashMap;
import java.util.Map;

public interface ZLogsBaseDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = new HashMap<>();

   @Override
   default Map<Integer, Component> getComponents() {
      if (COMPONENTS.isEmpty()) {
         for (ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT component : ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT.values()) {
            COMPONENTS.put(component.getIndex(), component);
         }
      }

      return COMPONENTS;
   }

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.ZLOGS_BASE;
   }

   String getLogType();

   Map<String, String> getCustomeFields();

   public static enum ZLOGS_BASE_COMPONENT implements Component {
      LOG_TYPE("log_type", 0),
      CUSTOM("custom", 1);

      private String value;
      private int index;

      private ZLOGS_BASE_COMPONENT(String name, int index) {
         this.value = name;
         this.index = index;
      }

      @Override
      public boolean isAllowedForLearn() {
         return false;
      }

      @Override
      public String getValue() {
         return this.value;
      }

      @Override
      public int getIndex() {
         return this.index;
      }

      @Override
      public String getName() {
         return this.name();
      }

      // $VF: synthetic method
      private static ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT[] $values() {
         return new ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT[]{LOG_TYPE, CUSTOM};
      }
   }
}
