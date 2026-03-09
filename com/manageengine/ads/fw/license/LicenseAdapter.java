package com.manageengine.ads.fw.license;

import com.adventnet.tools.prevalent.Wield;
import org.json.JSONObject;

public interface LicenseAdapter {
   boolean preLicenseUpgrade(JSONObject var1);

   void postLicenseUpgrade(JSONObject var1);

   default String getCustomTemplateCriteria() {
      return LicenseManager.getLicenseDetails().optString("COUNTRY");
   }

   default String getAMSExpiryDate(Wield licenseObj) {
      return licenseObj.getAMSExpiry();
   }
}
