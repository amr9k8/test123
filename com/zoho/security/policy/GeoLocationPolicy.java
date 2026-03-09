package com.zoho.security.policy;

import com.adventnet.iam.security.SecurityRequestWrapper;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.http.HttpServletRequest;

public class GeoLocationPolicy extends SecurityPolicyHandler {
   private List<GeoLocation> location = null;
   private List<GeoLocationRange> ranges = null;

   public GeoLocationPolicy(String value) {
      super(SecurityPolicyHandler.POLICY.GEO_LOCATION.name());
      this.parseAndAddLocations(value);
   }

   public GeoLocationPolicy(Double latitude, Double longitude) {
      super(SecurityPolicyHandler.POLICY.GEO_LOCATION.name());
      GeoLocation gLocation = new GeoLocation(latitude, longitude);
      this.addGeoLocation(gLocation);
   }

   public GeoLocationPolicy(Double[] latitude, Double[] longitude) {
      super(SecurityPolicyHandler.POLICY.GEO_LOCATION.name());
      GeoLocationRange range = new GeoLocationRange(latitude, longitude);
      this.addGeoLocationRange(range);
   }

   private void parseAndAddLocations(String value) {
      if (value.contains(",")) {
         String[] geoLocations = value.split(",");

         for (String geoLocation : geoLocations) {
            this.processSimpleLocation(geoLocation);
         }
      } else {
         this.processSimpleLocation(value);
      }
   }

   private void processSimpleLocation(String value) {
      if (value.contains("-")) {
         this.addGeoLocationRange(value);
      } else {
         this.addGeoLocation(value);
      }
   }

   private void addGeoLocationRange(String location) {
      GeoLocationRange range = new GeoLocationRange(location);
      this.addGeoLocationRange(range);
   }

   private void addGeoLocationRange(GeoLocationRange range) {
      if (this.ranges == null) {
         this.ranges = new ArrayList<>();
      } else {
         for (GeoLocationRange geoLocationRange : this.ranges) {
            if (geoLocationRange.isInRange(range)) {
               throw new SecurityPolicyException("LOCATION_ALREADY_EXIST");
            }
         }
      }

      this.ranges.add(range);
   }

   private void addGeoLocation(String location) {
      GeoLocation gLocation = new GeoLocation(location);
      this.addGeoLocation(gLocation);
   }

   private void addGeoLocation(GeoLocation gLocation) {
      if (this.location == null) {
         this.location = new ArrayList<>();
      } else if (this.location.contains(gLocation)) {
         throw new SecurityPolicyException("LOCATION_ALREADY_EXIST");
      }

      if (this.ranges != null) {
         for (GeoLocationRange geoLocationRange : this.ranges) {
            if (geoLocationRange.isInRange(gLocation)) {
               throw new SecurityPolicyException("LOCATION_ALREADY_EXIST");
            }
         }
      }

      this.location.add(gLocation);
   }

   @Override
   public boolean isAccessAllowed(HttpServletRequest request) {
      SecurityRequestWrapper secureRequest = (SecurityRequestWrapper)request;
      Double latitude = secureRequest.getDoubleParameter("_zlat");
      Double longitude = secureRequest.getDoubleParameter("_zlng");
      if (latitude != null && longitude != null) {
         GeoLocation reqLocation = new GeoLocation(latitude, longitude);
         if (this.location != null && this.location.contains(reqLocation)) {
            return true;
         } else {
            if (this.ranges != null) {
               for (GeoLocationRange range : this.ranges) {
                  if (range.isInRange(reqLocation)) {
                     return true;
                  }
               }
            }

            return false;
         }
      } else {
         return false;
      }
   }
}
