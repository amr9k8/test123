package com.zoho.waf.agent.location;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFCoordinateLocation {
   public static final String COORDINATE_LOCATION_RESOURCE_NAME = "coordinatelocation";
   public static final String LONGITUDE = "LONGITUDE";
   public static final String LATITUDE = "LATITUDE";
   public static final String NAME = "NAME";
   public static final String TYPE = "TYPE";
   private double longitude;
   private double latitude;
   private String name;
   private int type;

   public WAFCoordinateLocation(DataFormat data) {
      this.name = data.getString("NAME");
      this.longitude = WAFCommonUtil.toDouble(data.get("LONGITUDE"));
      this.latitude = WAFCommonUtil.toDouble(data.get("LATITUDE"));
      this.type = WAFCommonUtil.toInt(data.get("TYPE"));
   }

   public double getLatitude() {
      return this.latitude;
   }

   public double getLongitude() {
      return this.longitude;
   }

   public String getName() {
      return this.name;
   }

   public int getType() {
      return this.type;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("NAME", this.getName());
      data.put("TYPE", this.getType());
      data.put("LATITUDE", this.getLatitude());
      data.put("LONGITUDE", this.getLongitude());
      return data;
   }

   public static enum COORDINATE_TYPE {
      COORDINATE_LOCATION(0),
      AREA_COORDINATE(1);

      private int index;

      private COORDINATE_TYPE(int index) {
         this.index = index;
      }

      public int getIndex() {
         return this.index;
      }

      // $VF: synthetic method
      private static WAFCoordinateLocation.COORDINATE_TYPE[] $values() {
         return new WAFCoordinateLocation.COORDINATE_TYPE[]{COORDINATE_LOCATION, AREA_COORDINATE};
      }
   }
}
