package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.GPSCoordinateDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.HashMap;
import java.util.Map;

public class GPSCoordinate implements GPSCoordinateDefinition {
   private Map<Component, ParsedObject> parsedComponents;
   private double latitude = -1.0;
   private double longitude = -1.0;

   public GPSCoordinate(double latitude, double longitude) {
      this.latitude = latitude;
      this.longitude = longitude;
   }

   @Override
   public Object getValue() {
      return this;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (component instanceof GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT) {
         if (this.parsedComponents == null) {
            this.parsedComponents = new HashMap<>();
         }

         this.parsedComponents.put(component, componentValue);
      }
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT) {
         GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT coordComponents = (GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT)component;
         ParsedObject parsedObject = this.parsedComponents == null ? null : this.parsedComponents.get(coordComponents);
         if (parsedObject == null) {
            Object object = null;
            switch (coordComponents) {
               case LATITUDE:
                  object = this.latitude;
                  break;
               case LONGITUDE:
                  object = this.longitude;
            }

            parsedObject = new ParsedObject(object);
            this.setParsedComponentValue(component, parsedObject);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   @Override
   public Object getValidatedComponentValue(Component component) {
      if (component instanceof GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT) {
         GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT coordComponents = (GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT)component;
         switch (coordComponents) {
            case LATITUDE:
               return this.latitude;
            case LONGITUDE:
               return this.longitude;
         }
      }

      return null;
   }

   @Override
   public double getLatitude() {
      return this.latitude;
   }

   @Override
   public double getLongitude() {
      return this.longitude;
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash(this.latitude, this.longitude);
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         GPSCoordinate reference = (GPSCoordinate)obj;
         return Double.doubleToLongBits(this.latitude) == Double.doubleToLongBits(reference.latitude)
            && Double.doubleToLongBits(this.longitude) == Double.doubleToLongBits(reference.longitude);
      }
   }

   @Override
   public String toString() {
      StringBuilder geoCoordinateStrBuilder = new StringBuilder();
      geoCoordinateStrBuilder.append(this.latitude);
      geoCoordinateStrBuilder.append(":");
      geoCoordinateStrBuilder.append(this.longitude);
      return geoCoordinateStrBuilder.toString();
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = formatter.newInstance(TypeDefinition.TYPE.GPS_COORDINATE.getName());
      dataFormat.put("TYPE", TypeDefinition.TYPE.GPS_COORDINATE.getName());
      dataFormat.put(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LATITUDE.getName(), this.getLatitude());
      dataFormat.put(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LONGITUDE.getName(), this.getLongitude());
      return dataFormat;
   }
}
