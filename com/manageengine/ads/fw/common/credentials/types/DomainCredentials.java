package com.manageengine.ads.fw.common.credentials.types;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import org.json.JSONException;
import org.json.JSONObject;

public class DomainCredentials extends BaseCredential {
   public static final String DEFAULT_TYPE = "DOMAIN";
   protected String domain = null;
   protected String username = null;
   protected String password = null;

   public String getDomain() {
      return this.domain;
   }

   public void setDomain(String domain) {
      if (domain != null) {
         this.domain = domain.trim();
      } else {
         this.domain = null;
      }
   }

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
      credentialJson.put("TYPE", "DOMAIN");
      credentialJson.put("USERNAME", this.username);
      if (!hidePassword) {
         credentialJson.put("PASSWORD", this.password);
      }

      credentialJson.put("DOMAIN_NAME", this.domain);
      return credentialJson;
   }

   public void resolveDomainAndUserName() {
      if (this.username != null && !this.username.isEmpty()) {
         String customDomain = null;
         if (this.username.contains("@")) {
            customDomain = this.username.substring(this.username.indexOf("@") + 1);
            this.username = this.username.substring(0, this.username.indexOf("@"));
         } else if (this.username.contains("\\")) {
            customDomain = this.username.substring(0, this.username.indexOf("\\"));
            this.username = this.username.substring(this.username.indexOf("\\") + 1);
         } else if (this.username.contains("/")) {
            customDomain = this.username.substring(0, this.username.indexOf("/"));
            this.username = this.username.substring(this.username.indexOf("/") + 1);
         }

         if (customDomain != null) {
            this.domain = customDomain;
         }
      }
   }
}
