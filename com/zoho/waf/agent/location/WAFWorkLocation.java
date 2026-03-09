package com.zoho.waf.agent.location;

import com.zoho.waf.agent.ip.WAFIP;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;

public class WAFWorkLocation extends WAFLocation {
   public static final String CITY = "CITY";
   public static final String STATE = "STATE";
   public static final String COUNTRY_CODE = "COUNTRY_CODE";
   public static final String COUNTRY_NAME = "COUNTRY_NAME";
   public static final String ZIP_CODE = "ZIP_CODE";
   private String city;
   private String state;
   private String countryCode;
   private String countryName;
   private int zipCode;

   public WAFWorkLocation(DataFormat data) {
      super(data);
      this.city = data.getString("CITY");
      this.state = data.getString("STATE");
      this.countryName = data.getString("COUNTRY_NAME");
      this.countryCode = data.getString("COUNTRY_CODE");
      this.zipCode = WAFCommonUtil.toInt(data.get("ZIP_CODE"));
   }

   public String getCity() {
      return this.city;
   }

   public String getState() {
      return this.state;
   }

   public String getCountryCode() {
      return this.countryCode;
   }

   public String getCountryName() {
      return this.countryName;
   }

   public int getZipCode() {
      return this.zipCode;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("NAME", this.getName());
      data.put("TYPE", this.getType());
      data.put("CITY", this.city);
      data.put("STATE", this.state);
      data.put("COUNTRY_CODE", this.countryCode);
      data.put("COUNTRY_NAME", this.countryName);
      data.put("ZIP_CODE", this.zipCode);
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
