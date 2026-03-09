package com.manageengine.adssp.server.license;

import com.manageengine.ads.fw.license.LicenseAdapter;
import org.json.JSONObject;

public class LicenseAdapterImpl implements LicenseAdapter {
   public void postLicenseUpgrade(JSONObject jsonObject) {
   }

   public boolean preLicenseUpgrade(JSONObject jsonObject) {
      return true;
   }
}
