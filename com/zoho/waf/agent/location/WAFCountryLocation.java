package com.zoho.waf.agent.location;

import com.zoho.waf.agent.ip.WAFIP;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;

public class WAFCountryLocation extends WAFLocation {
   public static final String COUNTRY_LOCATION_RESOURCE_NAME = "countrylocation";
   public static final String COUNTRY_CODE = "COUNTRY_CODE";
   private String countryCode;

   public WAFCountryLocation(DataFormat data) {
      super(data);
      this.countryCode = data.getString("COUNTRY_CODE");
   }

   public String getCountryCode() {
      return this.countryCode;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("NAME", this.getName());
      data.put("TYPE", this.getType());
      data.put("COUNTRY_CODE", this.getCountryCode());
      if (this.locationIPs != null && !this.locationIPs.isEmpty()) {
         Collection<DataFormat> ipData = new ArrayList<>();

         for (WAFIP ip : this.getLocationIPs()) {
            ipData.add(ip.getData(formatter));
         }

         data.putChildViaFormat("IP_LIST", ipData);
      }

      if (this.coordinateLocationList != null && !this.coordinateLocationList.isEmpty()) {
         Collection<DataFormat> coordinateData = new ArrayList<>();

         for (WAFCoordinateLocation coordinate : this.getCoordinateList()) {
            coordinateData.add(coordinate.getData(formatter));
         }

         data.putChildViaFormat("COORDINATE_LIST", coordinateData);
      }

      return data;
   }
}
