package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.GPSCoordinateDefinition;
import com.zoho.waf.core.type.def.GeoIPDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class GeoIP implements GeoIPDefinition {
   private Map<Component, ParsedObject> parsedComponents;
   private String country;
   private String countryCode;
   private String region;
   private String city;
   private GPSCoordinate coordinate;

   public GeoIP(String country, String countryCode, String region, String city, double lat, double lon) {
      if (country != null && !StringUtil.isBlank(country)) {
         this.country = StringUtil.toLowerCase(country);
      }

      if (region != null && !StringUtil.isBlank(region)) {
         this.region = StringUtil.toLowerCase(region);
      }

      if (city != null && !StringUtil.isBlank(city)) {
         this.city = StringUtil.toLowerCase(city);
      }

      if (countryCode != null && !StringUtil.isBlank(countryCode)) {
         this.countryCode = countryCode;
      }

      this.coordinate = new GPSCoordinate(lat, lon);
   }

   @Override
   public Object getValue() {
      return this;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (component instanceof GeoIPDefinition.GEO_IP_COMPONENT) {
         if (this.parsedComponents == null) {
            this.parsedComponents = new HashMap<>();
         }

         this.parsedComponents.put(component, componentValue);
      }
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof GeoIPDefinition.GEO_IP_COMPONENT) {
         GeoIPDefinition.GEO_IP_COMPONENT locComponent = (GeoIPDefinition.GEO_IP_COMPONENT)component;
         ParsedObject parsedObject = this.parsedComponents == null ? null : this.parsedComponents.get(locComponent);
         if (parsedObject == null) {
            Object object = null;
            switch (locComponent) {
               case COUNTRY:
                  object = this.country;
                  break;
               case REGION:
                  object = this.region;
                  break;
               case CITY:
                  object = this.city;
                  break;
               case COORDINATE:
                  object = this.coordinate;
                  break;
               case COUNTRY_CODE:
                  object = this.countryCode;
            }

            parsedObject = new ParsedObject(object);
            this.setParsedComponentValue(locComponent, parsedObject);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   @Override
   public Object getValidatedComponentValue(Component component) {
      if (component instanceof GeoIPDefinition.GEO_IP_COMPONENT) {
         GeoIPDefinition.GEO_IP_COMPONENT locComponent = (GeoIPDefinition.GEO_IP_COMPONENT)component;
         switch (locComponent) {
            case COUNTRY:
               return this.country;
            case REGION:
               return this.region;
            case CITY:
               return this.city;
            case COORDINATE:
               return this.coordinate;
            case COUNTRY_CODE:
               return this.countryCode;
         }
      }

      return null;
   }

   @Override
   public String getCountry() {
      return this.country;
   }

   @Override
   public String getRegion() {
      return this.region;
   }

   @Override
   public String getCity() {
      return this.city;
   }

   @Override
   public GPSCoordinate getCoordinate() {
      return this.coordinate;
   }

   @Override
   public String getCountryCode() {
      return this.countryCode;
   }

   @Override
   public String toString() {
      StringBuilder geoIpStrBuilder = new StringBuilder();
      if (this.country != null) {
         geoIpStrBuilder.append(this.country + ":");
      } else {
         geoIpStrBuilder.append(":");
      }

      if (this.countryCode != null) {
         geoIpStrBuilder.append(this.countryCode + ":");
      } else {
         geoIpStrBuilder.append(":");
      }

      if (this.region != null) {
         geoIpStrBuilder.append(this.region + ":");
      } else {
         geoIpStrBuilder.append(":");
      }

      if (this.city != null) {
         geoIpStrBuilder.append(this.city + ":");
      } else {
         geoIpStrBuilder.append(":");
      }

      geoIpStrBuilder.append(this.getCoordinate().toString());
      return geoIpStrBuilder.toString();
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash(this.country, this.countryCode, this.city, this.region, this.coordinate.hashCode());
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
         GeoIP reference = (GeoIP)obj;
         return Objects.equals(this.city, reference.city)
            && Objects.equals(this.countryCode, reference.countryCode)
            && Objects.equals(this.country, reference.country)
            && Objects.equals(this.coordinate, reference.coordinate)
            && Objects.equals(this.region, reference.region);
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = formatter.newInstance(TypeDefinition.TYPE.GEO_IP.getName());
      dataFormat.put("TYPE", TypeDefinition.TYPE.GEO_IP.getName());
      dataFormat.put(GeoIPDefinition.GEO_IP_COMPONENT.COUNTRY.getName(), this.getCountry());
      dataFormat.put(GeoIPDefinition.GEO_IP_COMPONENT.REGION.getName(), this.getRegion());
      dataFormat.put(GeoIPDefinition.GEO_IP_COMPONENT.CITY.getName(), this.getCity());
      if (this.getCoordinate().getLatitude() != 0.0) {
         dataFormat.put(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LATITUDE.getName(), String.valueOf(this.getCoordinate().getLatitude()));
      }

      if (this.getCoordinate().getLongitude() != 0.0) {
         dataFormat.put(GPSCoordinateDefinition.GPS_COORDINATE_COMPONENT.LONGITUDE.getName(), String.valueOf(this.getCoordinate().getLongitude()));
      }

      return dataFormat;
   }
}
