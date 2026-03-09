package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.location.WAFLocation;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;

public class GeoFenceProtectionRule extends HttpAPIProtectionRule {
   public static final String NAME = "NAME";
   public static final String ACTION = "ACTION";
   public static final String ALLOW_LAN = "ALLOW_LAN";
   public static final String LOCATION_LIST = "LOCATION_LIST";
   private String name;
   private int action;
   private String type;
   private boolean allowLAN;
   private Collection<WAFLocation> locationList;

   public GeoFenceProtectionRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      this.name = data.getString("NAME");
      this.type = data.getString("TYPE");
      this.action = WAFCommonUtil.toInt(data.get("ACTION"));
      this.allowLAN = WAFCommonUtil.toBoolean(data.get("ALLOW_LAN"));
      this.initLocation(data.getAllChildAsFormat("LOCATION_LIST"));
   }

   @Override
   public String getName() {
      return this.name;
   }

   public int getAction() {
      return this.action;
   }

   public boolean getAllowLAN() {
      return this.allowLAN;
   }

   public Collection<WAFLocation> getLocationList() {
      return this.locationList;
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
   }

   private void initLocation(Collection<DataFormat> locationlist) {
      if (locationlist != null && !locationlist.isEmpty()) {
         this.locationList = new ArrayList<>();

         for (DataFormat locationData : locationlist) {
            WAFLocation location = new WAFLocation(locationData);
            this.locationList.add(location);
         }
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put("ACTION", this.getAction());
      data.put("ALLOW_LAN", this.getAllowLAN());
      if (this.getLocationList() != null) {
         Collection<DataFormat> locationData = new ArrayList<>();

         for (WAFLocation location : this.getLocationList()) {
            locationData.add(location.getData(formatter));
         }

         data.putChildViaFormat("LOCATION_LIST", locationData);
      }

      return data;
   }

   public static enum ACTION_TYPE {
      ALLOW(0),
      BLOCK(1);

      private int index;

      private ACTION_TYPE(int index) {
         this.index = index;
      }

      public int getIndex() {
         return this.index;
      }

      // $VF: synthetic method
      private static GeoFenceProtectionRule.ACTION_TYPE[] $values() {
         return new GeoFenceProtectionRule.ACTION_TYPE[]{ALLOW, BLOCK};
      }
   }
}
