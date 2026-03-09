package com.zoho.waf.agent.location;

import com.zoho.waf.agent.ip.WAFIP;
import com.zoho.waf.core.type.IPStore;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;

public class WAFLocation implements DataFormattable {
   public static final String LOCATION_RESOURCE_NAME = "location";
   public static final String IP_LOCATION = "iplocation";
   public static final String COORDINATE_LOCATION_RESOURCE_NAME = "coordinatelocation";
   public static final String NAME = "NAME";
   public static final String TYPE = "TYPE";
   private String name;
   private int type;
   public static final String IP_LIST = "IP_LIST";
   protected static final String COORDINATE_LIST = "COORDINATE_LIST";
   protected Collection<WAFIP> locationIPs;
   protected IPStore ipStore;
   protected Collection<WAFCoordinateLocation> coordinateLocationList;

   public WAFLocation(DataFormat data) {
      this.name = data.getString("NAME");
      this.type = WAFCommonUtil.toInt(data.get("TYPE"));
      Collection<DataFormat> ipListData = data.getAllChildAsFormat("IP_LIST");
      if (ipListData != null) {
         this.ipStore = new IPStore();
         this.ipStore.add(ipListData);
         this.initIP(ipListData);
      }

      this.initCoordinate(data.getAllChildAsFormat("COORDINATE_LIST"));
   }

   public String getName() {
      return this.name;
   }

   public int getType() {
      return this.type;
   }

   public IPStore getIPStore() {
      return this.ipStore;
   }

   public Collection<WAFIP> getLocationIPs() {
      return this.locationIPs;
   }

   public Collection<WAFCoordinateLocation> getCoordinateList() {
      return this.coordinateLocationList;
   }

   private void initIP(Collection<DataFormat> data) {
      if (data != null && !data.isEmpty()) {
         this.locationIPs = new ArrayList<>();

         for (DataFormat ipData : data) {
            WAFIP ip = new WAFIP(ipData);
            this.locationIPs.add(ip);
         }
      }
   }

   private void initCoordinate(Collection<DataFormat> data) {
      if (data != null && !data.isEmpty()) {
         this.coordinateLocationList = new ArrayList<>();

         for (DataFormat coordinateData : data) {
            WAFCoordinateLocation coordinateLocation = null;
            int type = WAFCommonUtil.toInt(coordinateData.get("TYPE"));
            WAFCoordinateLocation.COORDINATE_TYPE coordinateType = WAFCoordinateLocation.COORDINATE_TYPE.values()[type];
            switch (coordinateType) {
               case COORDINATE_LOCATION:
                  coordinateLocation = new WAFCoordinateLocation(coordinateData);
                  break;
               case AREA_COORDINATE:
                  coordinateLocation = new WAFAreaCoordinate(coordinateData);
            }

            this.coordinateLocationList.add(coordinateLocation);
         }
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("NAME", this.getName());
      data.put("TYPE", this.getType());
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

   public static enum LOCATION_TYPE {
      LOCATION(0),
      COUNTRY_LOCATION(1),
      WORK_LOCATION(2);

      private int index;

      private LOCATION_TYPE(int index) {
         this.index = index;
      }

      public int getIndex() {
         return this.index;
      }

      // $VF: synthetic method
      private static WAFLocation.LOCATION_TYPE[] $values() {
         return new WAFLocation.LOCATION_TYPE[]{LOCATION, COUNTRY_LOCATION, WORK_LOCATION};
      }
   }
}
