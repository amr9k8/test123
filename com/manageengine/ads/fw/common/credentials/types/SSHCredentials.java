package com.manageengine.ads.fw.common.credentials.types;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.util.JSONUtil;
import org.json.JSONException;
import org.json.JSONObject;

public class SSHCredentials extends BaseCredential {
   public static final String DEFAULT_TYPE = "SSH";
   private String username = null;
   private String authChallenge = null;
   private String passphrase = null;
   private Integer port = null;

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

   public String getAuthChallenge() {
      return this.authChallenge;
   }

   public void setAuthChallenge(String authChallenge) {
      this.authChallenge = authChallenge;
   }

   public void setPort(Integer port) {
      this.port = port;
   }

   public Integer getPort() {
      return this.port;
   }

   @Override
   public JSONObject credentialJson(boolean hidePassword) throws JSONException {
      JSONObject credentialJson = new JSONObject();
      String type = this.credentialType.getType();
      credentialJson.put("TYPE", type == null ? "SSH" : type);
      credentialJson.put("USERNAME", JSONUtil.checkAndGetJSONNull(this.username));
      if (!hidePassword) {
         if (this.authChallenge != null) {
            credentialJson.put("AUTH_CHALLENGE", this.authChallenge);
         }

         if (this.passphrase != null) {
            credentialJson.put("PASSPHRASE", this.passphrase);
         }
      } else {
         credentialJson.put("AUTH_CHALLENGE", JSONObject.NULL);
         credentialJson.put("PASSPHRASE", JSONObject.NULL);
      }

      credentialJson.put("PORT", JSONUtil.checkAndGetJSONNull(this.port));
      return credentialJson;
   }

   public String getPassphrase() {
      return this.passphrase;
   }

   public void setPassphrase(String passphrase) {
      this.passphrase = passphrase;
   }
}
