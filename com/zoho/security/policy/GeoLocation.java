package com.zoho.security.policy;

import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GeoLocation {
   private static final Logger LOGGER = Logger.getLogger(GeoLocation.class.getName());
   Double latitude = null;
   Double longitude = null;

   public GeoLocation(String location) {
      String[] components = location.split(":");
      if (components.length != 2) {
         throw new SecurityPolicyException("INVALID_GEO_LOCATION_FORMAT");
      } else {
         try {
            this.latitude = Double.parseDouble(components[0]);
            this.longitude = Double.parseDouble(components[1]);
         } catch (NumberFormatException var4) {
            LOGGER.log(Level.SEVERE, "Number format exception for Latitude - Longitude : {0}", location);
            throw new SecurityPolicyException("INVALID_GEO_LOCATION_FORMAT");
         }
      }
   }

   public GeoLocation(Double latitude, Double longitude) {
      this.latitude = latitude;
      this.longitude = longitude;
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.latitude, this.longitude);
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == this) {
         return true;
      } else if (!(obj instanceof GeoLocation)) {
         return false;
      } else {
         GeoLocation comp = (GeoLocation)obj;
         return this.latitude.equals(comp.latitude) && this.longitude.equals(comp.longitude);
      }
   }
}
