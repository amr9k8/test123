package com.zoho.security.policy;

import java.util.logging.Level;
import java.util.logging.Logger;

public class GeoLocationRange {
   private static final Logger LOGGER = Logger.getLogger(GeoLocationRange.class.getName());
   GeoLocation from = null;
   GeoLocation to = null;

   public GeoLocationRange(Double[] latitudes, Double[] longitudes) {
      if (latitudes.length == 2 && longitudes.length == 2) {
         this.setCoordinates(latitudes, longitudes);
      } else {
         throw new SecurityPolicyException("INVALID_GEO_LOCATION_FORMAT");
      }
   }

   public GeoLocationRange(String location) {
      if (location.contains(":")) {
         String[] components = location.split(":");
         if (components.length != 2) {
            throw new SecurityPolicyException("INVALID_GEO_LOCATION_FORMAT");
         }

         String latComp = components[0];
         Double[] latitude = null;
         if (latComp.contains("-")) {
            latitude = this.getCoordinate(latComp);
         }

         String longComp = components[1];
         Double[] longitude = null;
         if (longComp.contains("-")) {
            longitude = this.getCoordinate(longComp);
         }

         if (latitude == null || longitude == null) {
            throw new SecurityPolicyException("INVALID_GEO_LOCATION_FORMAT");
         }

         this.setCoordinates(latitude, longitude);
      }
   }

   private void setCoordinates(Double[] latitudes, Double[] longitudes) {
      Double lat0 = latitudes[0];
      Double lat1 = latitudes[1];
      Double lng0 = longitudes[0];
      Double lng1 = longitudes[1];
      if (lat0 > lat1) {
         Double tmp = lat1;
         lat1 = lat0;
         lat0 = tmp;
      }

      if (lng0 > lng1) {
         Double tmp = lng1;
         lng1 = lng0;
         lng0 = tmp;
      }

      this.from = new GeoLocation(lat0, lng0);
      this.to = new GeoLocation(lat1, lng1);
   }

   private Double[] getCoordinate(String value) {
      String[] components = value.split("-");
      if (components.length != 2) {
         return null;
      } else {
         Double[] result = new Double[2];

         try {
            result[0] = Double.parseDouble(components[0]);
            result[1] = Double.parseDouble(components[1]);
            return result;
         } catch (NumberFormatException var5) {
            LOGGER.log(Level.SEVERE, "Number format exception for Latitude or Longitude : {0}", value);
            throw new SecurityPolicyException("INVALID_GEO_LOCATION_FORMAT");
         }
      }
   }

   public boolean isInRange(Double latitude, Double longitude) {
      return this.from.latitude < latitude && this.to.latitude > latitude && this.from.longitude < longitude && this.to.longitude > longitude;
   }

   public boolean isInRange(GeoLocation location) {
      return this.from.latitude < location.latitude
         && this.to.latitude > location.latitude
         && this.from.longitude < location.longitude
         && this.to.longitude > location.longitude;
   }

   public boolean isInRange(GeoLocationRange range) {
      return this.from.latitude < range.from.latitude
         && this.to.latitude > range.to.latitude
         && this.from.longitude < range.from.longitude
         && this.to.longitude > range.to.longitude;
   }
}
