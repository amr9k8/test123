package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.GPSCoordinate;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface GeoIPDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(GeoIPDefinition.GEO_IP_COMPONENT.values())
      .collect(Collectors.toMap(GeoIPDefinition.GEO_IP_COMPONENT::getIndex, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   String getCountry();

   String getRegion();

   String getCity();

   String getCountryCode();

   GPSCoordinate getCoordinate();

   public static enum GEO_IP_COMPONENT implements Component {
      COUNTRY("COUNTRY", 1),
      REGION("REGION", 2),
      CITY("CITY", 3),
      COORDINATE("COORDINATE", 4),
      COUNTRY_CODE("COUNTRY_CODE", 5);

      private String name;
      private int index;

      private GEO_IP_COMPONENT(String name, int index) {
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
      private static GeoIPDefinition.GEO_IP_COMPONENT[] $values() {
         return new GeoIPDefinition.GEO_IP_COMPONENT[]{COUNTRY, REGION, CITY, COORDINATE, COUNTRY_CODE};
      }
   }
}
