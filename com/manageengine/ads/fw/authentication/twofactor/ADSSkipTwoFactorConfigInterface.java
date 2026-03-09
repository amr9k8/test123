package com.manageengine.ads.fw.authentication.twofactor;

import org.json.JSONObject;

public interface ADSSkipTwoFactorConfigInterface {
   JSONObject getTechniciansConfig(JSONObject var1);

   void saveSkipTFAConfig(JSONObject var1);

   JSONObject getSkippedTFATechniciansDetails();
}
