package com.manageengine.ads.fw.common.credentials.types;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import org.json.JSONException;
import org.json.JSONObject;

public class GoogleCertAuthCredential extends BaseCredential {
   public static final String DEFAULT_TYPE = "GOOGLE_CERT_OAUTH2";
   private String clientKey;
   private String privateKey;
   private String privateKeyId;
   private String clientEmail;

   public String getClientKey() {
      return this.clientKey;
   }

   public void setClientKey(String clientKey) {
      this.clientKey = clientKey;
   }

   public String getPrivateKey() {
      return this.privateKey;
   }

   public void setPrivateKey(String privateKey) {
      this.privateKey = privateKey;
   }

   public String getPrivateKeyId() {
      return this.privateKeyId;
   }

   public void setPrivateKeyId(String privateKeyId) {
      this.privateKeyId = privateKeyId;
   }

   public String getClientEmail() {
      return this.clientEmail;
   }

   public void setClientEmail(String clientEmail) {
      this.clientEmail = clientEmail;
   }

   @Override
   public JSONObject credentialJson(boolean hidePassword) throws JSONException {
      JSONObject credentialJson = new JSONObject();
      credentialJson.put("TYPE", "GOOGLE_CERT_OAUTH2");
      credentialJson.put("PRIVATE_KEY_ID", this.getPrivateKeyId());
      credentialJson.put("CLIENT_ID", this.getClientKey());
      credentialJson.put("CLIENT_EMAIL", this.getClientEmail());
      if (!hidePassword) {
         credentialJson.put("PRIVATE_KEY", this.getPrivateKey());
      }

      return credentialJson;
   }
}
