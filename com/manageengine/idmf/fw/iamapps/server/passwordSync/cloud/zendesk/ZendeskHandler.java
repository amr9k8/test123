package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.zendesk;

import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

public class ZendeskHandler extends IDMBasePasswordSyncAppImpl {
   ZendeskAuthentication zauth = new ZendeskAuthentication();
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host = null;
   private JSONObject status = new JSONObject();
   URL url;
   HttpURLConnection huc;
   private String domain;
   private String email;
   private String domainName;
   private String stringUrl;
   int start;
   int end;
   long userId;
   String operation;

   public String getUserName(String mail, String domain) {
      if (!StrUtil.isValidEmailID(mail)) {
         mail = mail + "@" + domain;
      }

      return mail;
   }

   private void openConnection(JSONObject host) throws Exception {
      try {
         this.setProxySettings();
         this.host = host;
         this.domain = (String)host.get("DOMAIN_NAME");
         this.email = (String)host.get("USER_NAME");
         String admin_pass = (String)host.get("PASSWORD");
         if (this.domain.startsWith("https")) {
            this.start = 8;
         } else {
            this.start = 0;
         }

         if (this.domain.endsWith("zendesk.com")) {
            this.end = this.domain.indexOf(".zendesk");
            this.domainName = this.domain.substring(this.start, this.end);
         } else {
            this.domainName = this.domain;
         }

         this.email = this.getUserName(this.email, this.domainName);
         this.stringUrl = "https://" + this.domainName + ".zendesk.com/api/v2/groups.json?";
         this.url = new URL(this.stringUrl);
         this.huc = (HttpURLConnection)this.url.openConnection();
         String userpass = this.email + ":" + admin_pass;
         String basicAuth = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
         this.huc.setRequestProperty("Authorization", basicAuth);
         BufferedReader in = new BufferedReader(new InputStreamReader(this.huc.getInputStream()));

         String inputLine;
         while ((inputLine = in.readLine()) != null) {
            int s = inputLine.indexOf("id");
            int e = inputLine.indexOf(",", s + 4);
            String uId = inputLine.substring(s + 4, e);
            this.userId = Long.parseLong(uId);
         }

         in.close();
         return;
      } catch (MalformedURLException var10) {
         Logger.getLogger("IDMFLogger").log(Level.SEVERE, null, var10);
      } catch (FileNotFoundException var11) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.error_in_domain_name");
      } catch (NumberFormatException var12) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.error_in_username_or_password");
      } catch (IOException var13) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.access_denied");
      } catch (Exception var14) {
         logger.log(Level.INFO, "Problem while connecting zendesk domain. [{0}]", var14.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.internal_error");
         if (var14.getMessage().equalsIgnoreCase("INVALID_PROXY_SETTINGS")) {
            this.status.put("eSTATUS", "idm.iamapps.pwdsync.error.proxy_error_message");
         }
      }
   }

   private void closeConnection() throws Exception {
      try {
         this.huc.disconnect();
      } catch (Exception var2) {
         logger.log(Level.INFO, "Problem while closing zendesk domain. [{0}]", var2.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.internal_error");
      }
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      try {
         this.zauth.authenticate(details);
         return true;
      } catch (Exception var3) {
         throw new ZendeskException("idm.nonad.pwdsync.zendesk.internal_error");
      }
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = new JSONObject();
      this.host.put("DOMAIN_NAME", (String)details.get("DOMAIN_NAME"));
      this.host.put("USER_NAME", (String)details.get("USER_NAME"));
      this.host.put("PASSWORD", (String)details.get("PASSWORD"));
      return this.host;
   }

   public boolean getUserId(JSONObject details) throws Exception {
      this.host = details;
      this.domain = (String)this.host.get("DOMAIN_NAME");
      this.email = (String)this.host.get("USER_NAME");
      String admin_pass = (String)this.host.get("PASSWORD");
      String mappedUserValue = (String)this.host.get("END_USER_NAME");
      Boolean isAutoLinked = this.host.optBoolean("IS_AUTO_LINKING_ENABLED");
      String appAttribName = (String)details.get("MAPPED_APP_ATTRIBUTE");
      if (this.domain.startsWith("https")) {
         this.start = 8;
      } else {
         this.start = 0;
      }

      if (this.domain.endsWith("zendesk.com")) {
         this.end = this.domain.indexOf(".zendesk");
         this.domainName = this.domain.substring(this.start, this.end);
      } else {
         this.domainName = this.domain;
      }

      this.email = this.getUserName(this.email, this.domainName);
      if (!isAutoLinked) {
         mappedUserValue = this.getUserName(mappedUserValue, this.domainName);
      }

      logger.log(Level.INFO, "Mapped Attribute name for the provider is {0}", appAttribName);
      String query = "type:user " + appAttribName + ":" + mappedUserValue;
      logger.log(Level.INFO, "Executing Zendesk search for the user {0}", query);
      query = URLEncoder.encode(query, "UTF-8");
      this.stringUrl = "https://" + this.domainName + ".zendesk.com/api/v2/users/search.json?query=" + query;

      try {
         this.url = new URL(this.stringUrl);
         HttpURLConnection uc = (HttpURLConnection)this.url.openConnection();
         String userpass = this.email + ":" + admin_pass;
         String basicAuth = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
         uc.setRequestProperty("Authorization", basicAuth);
         BufferedReader in = new BufferedReader(new InputStreamReader(uc.getInputStream()));
         JSONObject resultData = new JSONObject(IOUtils.toString(in));
         int resultCount = resultData.getInt("count");
         if (resultCount == 1) {
            this.userId = resultData.getJSONArray("users").getJSONObject(0).getLong("id");
            return true;
         }

         if (resultCount == 0) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.username_not_found");
         } else if (resultCount > 1) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.multiple_accounts_matched");
         }
      } catch (MalformedURLException var13) {
         Logger.getLogger("IDMFLogger").log(Level.SEVERE, null, var13);
      } catch (IOException var14) {
         Logger.getLogger("IDMFLogger").log(Level.SEVERE, null, var14);
      }

      return false;
   }

   public void passwordOps(JSONObject details) throws Exception {
      try {
         this.openConnection(details);

         try {
            if (this.getUserId(details)) {
               this.host = details;
               String password = (String)this.host.get("NEW_PASSWORD");
               this.domain = (String)this.host.get("DOMAIN_NAME");
               this.email = (String)this.host.get("USER_NAME");
               String admin_pass = (String)this.host.get("PASSWORD");
               if (this.domain.startsWith("https")) {
                  this.start = 8;
               } else {
                  this.start = 0;
               }

               if (this.domain.endsWith("zendesk.com")) {
                  this.end = this.domain.indexOf(".zendesk");
                  this.domainName = this.domain.substring(this.start, this.end);
               } else {
                  this.domainName = this.domain;
               }

               this.email = this.getUserName(this.email, this.domainName);
               password = URLEncoder.encode(password, "UTF-8");
               this.stringUrl = "https://" + this.domainName + ".zendesk.com/api/v2/users/" + this.userId + "/password.json?password=" + password;
               this.url = new URL(this.stringUrl);
               HttpURLConnection uc = (HttpURLConnection)this.url.openConnection();
               uc.setRequestMethod("POST");
               String userpass = this.email + ":" + admin_pass;
               String basicAuth = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
               uc.setRequestProperty("Authorization", basicAuth);
               uc.setDoOutput(true);
               int responseCode = uc.getResponseCode();
               if (responseCode == 200) {
                  logger.log(
                     Level.INFO, "Password {0} in zendesk App for the user: {1} has done", new Object[]{this.operation, (String)this.host.get("END_USER_NAME")}
                  );
                  this.status.put("sSTATUS", "idm.nonad.pwdsync.zendesk.password_" + this.operation + "_success");
               } else if (responseCode == 422) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.invalid_password_txt");
               } else if (responseCode == 404) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.account_expired");
               } else {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.reset_internal_error");
               }
            }
         } catch (MalformedURLException var8) {
            Logger.getLogger("IDMFLogger").log(Level.SEVERE, null, var8);
         } catch (NumberFormatException var9) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.username_not_found");
         } catch (Exception var10) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.reset_internal_error");
         }
      } catch (Exception var11) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.network_error");
      }
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      this.operation = "reset";
      this.passwordOps(details);
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.operation = "change";
      this.passwordOps(details);
   }

   public JSONObject getStatus() {
      try {
         if (this.status.has("eSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("eSTATUS") + "_message");
         } else if (this.status.has("sSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("sSTATUS") + "_message");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }

      return this.status;
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      try {
         this.setProxySettings();
         this.host = details;
         this.domain = (String)this.host.get("DOMAIN_NAME");
         this.email = (String)this.host.get("USER_NAME");
         String password = (String)this.host.get("PASSWORD");
         if (this.domain.startsWith("https")) {
            this.start = 8;
         } else {
            this.start = 0;
         }

         if (this.domain.endsWith("zendesk.com")) {
            this.end = this.domain.indexOf(".zendesk");
            this.domainName = this.domain.substring(this.start, this.end);
         } else {
            this.domainName = this.domain;
         }

         this.email = this.getUserName(this.email, this.domainName);
         this.stringUrl = "https://" + this.domainName + ".zendesk.com/api/v2/users/me.json?";
         this.url = new URL(this.stringUrl);
         HttpURLConnection uc = (HttpURLConnection)this.url.openConnection();
         String userpass = this.email + ":" + password;
         String basicAuth = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
         uc.setRequestProperty("Authorization", basicAuth);
         BufferedReader in = new BufferedReader(new InputStreamReader(uc.getInputStream()));

         String inputLine;
         while ((inputLine = in.readLine()) != null) {
            int s = inputLine.indexOf("id");
            int e = inputLine.indexOf(",", s + 4);
            String uId = inputLine.substring(s + 4, e);
            this.userId = Long.parseLong(uId);
         }

         in.close();
         return true;
      } catch (MalformedURLException var11) {
         Logger.getLogger("IDMFLogger").log(Level.SEVERE, null, var11);
      } catch (FileNotFoundException var12) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.error_in_domain_name");
      } catch (NumberFormatException var13) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.error_in_username_or_password");
      } catch (UnknownHostException var14) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.check_your_network_connections");
      } catch (IOException var15) {
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.access_denied");
      } catch (Exception var16) {
         logger.log(Level.INFO, "Problem while connecting zendesk domain. [{0}]", var16.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.zendesk.internal_error");
      }

      throw new ZendeskException((String)this.status.get("eSTATUS"));
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
