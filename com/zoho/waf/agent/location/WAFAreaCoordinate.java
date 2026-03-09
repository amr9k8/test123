package com.zoho.waf.agent.location;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFAreaCoordinate extends WAFCoordinateLocation {
   public static final String RADIUS = "RADIUS";
   private int radius;

   public WAFAreaCoordinate(DataFormat data) {
      super(data);
      this.radius = WAFCommonUtil.toInt(data.get("RADIUS"));
   }

   public int getRadius() {
      return this.radius;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("NAME", this.getName());
      data.put("LATITUDE", this.getLatitude());
      data.put("TYPE", this.getType());
      data.put("LONGITUDE", this.getLongitude());
      data.put("RADIUS", this.getRadius());
      return data;
   }
}
