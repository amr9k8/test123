package com.manageengine.ads.fw.common.credentials.types;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.Base64;
import org.json.JSONException;
import org.json.JSONObject;

public class BasicCredentials extends BaseCredential {
   public static final String DEFAULT_TYPE = "BASIC";
   private String username;
   private String password;

   public String getUserName() {
      return this.username;
   }

   public void setUserName(String username) {
      if (username != null) {
         this.username = username.trim();
      } else {
         this.username = null;
      }
   }

   public String getPassword() {
      return this.password;
   }

   public void setPassword(String password) {
      this.password = password;
   }

   @Override
   public JSONObject credentialJson(boolean hidePassword) throws JSONException {
      JSONObject credentialJson = new JSONObject();
      credentialJson.put("TYPE", "BASIC");
      credentialJson.put("AUTHENTICATION_SCHEME", "Basic");
      credentialJson.put("USERNAME", JSONUtil.checkAndGetJSONNull(this.username));
      credentialJson.put("EMAIL", JSONUtil.checkAndGetJSONNull(this.username));
      if (!hidePassword) {
         credentialJson.put("PASSWORD", JSONUtil.checkAndGetJSONNull(this.password));
      } else {
         credentialJson.put("PASSWORD", JSONObject.NULL);
      }

      return credentialJson;
   }

   @Override
   public String getAuthorizationToken() {
      JSONObject basicCredentialObject = this.credentialObject(Boolean.FALSE);
      String authToken = basicCredentialObject.optString("USERNAME") + ":" + basicCredentialObject.optString("PASSWORD", "*");
      return Base64.getEncoder().encodeToString(authToken.getBytes());
   }
}
