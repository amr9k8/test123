package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface UseragentDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(UseragentDefinition.USERAGENT_COMPONENT.values())
      .collect(Collectors.toMap(UseragentDefinition.USERAGENT_COMPONENT::getIndex, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   String getDeviceName();

   String getDeviceType();

   String getOsName();

   int getOsMajorVersion();

   int getOsMinorVersion();

   String getBrowserName();

   int getBrowserMajorVersion();

   int getBrowserMinorVersion();

   public static enum USERAGENT_COMPONENT implements Component {
      DEVICE_NAME("DEVICE_NAME", 1),
      DEVICE_TYPE("DEVICE_TYPE", 2),
      OS_NAME("OS_NAME", 3),
      OS_MAJOR_VERSION("OS_MAJOR_VERSION", 4),
      OS_MINOR_VERSION("OS_MINOR_VERSION", 5),
      BROWSER_NAME("BROWSER_NAME", 6),
      BROWSER_MAJOR_VERSION("BROWSER_MAJOR_VERSION", 7),
      BROWSER_MINOR_VERSION("BROWSER_MINOR_VERSION", 8);

      String name;
      int index;

      private USERAGENT_COMPONENT(String name, int index) {
         this.name = name;
         this.index = index;
      }

      @Override
      public String getValue() {
         return this.name;
      }

      @Override
      public int getIndex() {
         return this.index;
      }

      @Override
      public boolean isAllowedForLearn() {
         return false;
      }

      @Override
      public String getName() {
         return this.name();
      }

      // $VF: synthetic method
      private static UseragentDefinition.USERAGENT_COMPONENT[] $values() {
         return new UseragentDefinition.USERAGENT_COMPONENT[]{
            DEVICE_NAME, DEVICE_TYPE, OS_NAME, OS_MAJOR_VERSION, OS_MINOR_VERSION, BROWSER_NAME, BROWSER_MAJOR_VERSION, BROWSER_MINOR_VERSION
         };
      }
   }
}
