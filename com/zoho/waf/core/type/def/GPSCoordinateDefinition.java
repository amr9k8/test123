package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface GPSCoordinateDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.values())
      .collect(Collectors.toMap(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT::getIndex, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   double getLatitude();

   double getLongitude();

   public static enum GPS_COORDINATE_COMPONENT implements Component {
      LATITUDE("LATITUDE", 1),
      LONGITUDE("LONGITUDE", 2);

      private String name;
      private int index;

      private GPS_COORDINATE_COMPONENT(String name, int index) {
         this.name = name;
         this.index = index;
      }

      @Override
      public String getValue() {
         return this.name;
      }

      @Override
      public String getName() {
         return this.name();
      }

      @Override
      public int getIndex() {
         return this.index;
      }

      @Override
      public boolean isAllowedForLearn() {
         return false;
      }

      // $VF: synthetic method
      private static GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT[] $values() {
         return new GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT[]{LATITUDE, LONGITUDE};
      }
   }
}
