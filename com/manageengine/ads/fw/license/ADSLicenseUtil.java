package com.manageengine.ads.fw.license;

import org.json.JSONArray;
import org.json.JSONObject;

public abstract class ADSLicenseUtil {
   public abstract JSONArray getLicenseParamDetails(JSONObject var1);

   public static String getDetailsFromLicense(String comp, String prop) {
      String propcount = null;

      try {
         propcount = LicenseManager.getPropertyValue(comp, prop);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return propcount;
   }
}
