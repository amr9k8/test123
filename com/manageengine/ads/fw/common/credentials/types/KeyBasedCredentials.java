package com.manageengine.ads.fw.common.credentials.types;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import org.json.JSONException;
import org.json.JSONObject;

public class KeyBasedCredentials extends BaseCredential {
   private String authToken;
   private static final String DEFAULT_TYPE = "KEY_BASED";

   public String getAuthToken() {
      return this.authToken;
   }

   public void setAuthToken(String authToken) {
      this.authToken = authToken;
   }

   @Override
   public JSONObject credentialJson(boolean hidePassword) throws JSONException {
      JSONObject credentialJson = new JSONObject();
      credentialJson.put("TYPE", "KEY_BASED");
      credentialJson.put("AUTHENTICATION_SCHEME", "Basic");
      if (!hidePassword) {
         credentialJson.put("AUTH_TOKEN", this.getAuthToken());
      }

      return credentialJson;
   }

   @Override
   public String getAuthorizationToken() {
      return this.getAuthToken();
   }
}
