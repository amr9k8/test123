package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.google;

import com.google.api.client.auth.oauth2.TokenResponseException;
import com.google.api.client.googleapis.auth.oauth2.GoogleCredential;
import com.google.api.client.googleapis.auth.oauth2.GoogleCredential.Builder;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.http.HttpRequest;
import com.google.api.client.http.HttpRequestInitializer;
import com.google.api.client.http.HttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.jackson2.JacksonFactory;
import com.google.api.client.util.SecurityUtils;
import com.google.api.services.admin.directory.Directory;
import com.google.api.services.admin.directory.Directory.Users.Update;
import com.google.api.services.admin.directory.model.User;
import com.google.api.services.admin.directory.model.Users;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.httpclient.auth.AuthenticationException;
import org.json.JSONException;
import org.json.JSONObject;

public class GoogleHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private HttpTransport httpTransport;
   private JacksonFactory jFactory;
   private GoogleCredential credential;
   private JSONObject host;
   private JSONObject status = new JSONObject();
   private String domain;
   private String email;
   public String basePath = System.getProperty("user.dir") + File.separator;
   String operation;

   private HttpRequestInitializer setHttpTimeout(final HttpRequestInitializer requestInitializer) {
      return new HttpRequestInitializer() {
         public void initialize(HttpRequest httpRequest) throws IOException {
            requestInitializer.initialize(httpRequest);
            httpRequest.setConnectTimeout(1800000);
            httpRequest.setReadTimeout(1800000);
         }
      };
   }

   private void openConnection(JSONObject details) throws Exception {
      String APPLICATION_NAME = "PASSWORD_SYNC";
      String SERVICE_ACCOUNT_EMAIL = (String)details.get("SERVICE_ACC_EMAIL");
      String SERVICE_ACCOUNT_USER = (String)details.get("USER_NAME");
      this.httpTransport = new NetHttpTransport();
      this.jFactory = new JacksonFactory();

      try {
         InputStream inputStream = null;
         if (details.has("P12_KEY")) {
            inputStream = new ByteArrayInputStream(GoogleAuthentication.getDecodedBytesFromEncodedBinaryURLString(details.optString("P12_KEY", null)));
         }

         this.credential = new Builder()
            .setTransport(this.httpTransport)
            .setJsonFactory(this.jFactory)
            .setServiceAccountId(SERVICE_ACCOUNT_EMAIL)
            .setServiceAccountScopes(
               Arrays.asList(
                  "https://www.googleapis.com/auth/admin.directory.user",
                  "https://www.googleapis.com/auth/admin.directory.group",
                  "https://www.googleapis.com/auth/admin.directory.orgunit"
               )
            )
            .setServiceAccountUser(SERVICE_ACCOUNT_USER)
            .setServiceAccountPrivateKey(
               SecurityUtils.loadPrivateKeyFromKeyStore(SecurityUtils.getPkcs12KeyStore(), inputStream, "notasecret", "privatekey", "notasecret")
            )
            .build();
         return;
      } catch (TokenResponseException var7) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var7);
         if (var7.toString().contains("email")) {
            logger.log(Level.INFO, "Invalid Email");
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00014"));
         } else if (var7.toString().contains("invalid_grant")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00002"));
            logger.log(Level.INFO, "Invalid Credentials (or) Grant");
         }
      } catch (GoogleJsonResponseException var8) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var8);
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00003"));
         logger.log(Level.INFO, "API is disabled");
      } catch (AuthenticationException var9) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var9);
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00004"));
      } catch (Exception var10) {
         logger.log(Level.INFO, "Problem while connecting Google domain. {0} ", var10.getMessage());
         logger.log(Level.INFO, "Exception :: ", (Throwable)var10);
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
      }

      throw new GoogleException((String)this.status.get("eSTATUS"));
   }

   @Override
   public boolean authenticate(JSONObject details) throws GeneralSecurityException, IOException, URISyntaxException, JSONException, GoogleException {
      String APPLICATION_NAME = "PASSWORD_SYNC";

      try {
         this.openConnection(this.getHostInfo(details));
         Directory service = new com.google.api.services.admin.directory.Directory.Builder(
               this.httpTransport, this.jFactory, this.setHttpTimeout(this.credential)
            )
            .setApplicationName("PASSWORD_SYNC")
            .build();
         List<User> allUsers = new ArrayList<>();
         com.google.api.services.admin.directory.Directory.Users.List grequest = service.users().list().setCustomer("my_customer");

         do {
            Users currentPage = (Users)grequest.execute();
            allUsers.addAll(currentPage.getUsers());
            grequest.setPageToken(currentPage.getNextPageToken());
         } while (grequest.getPageToken() != null && grequest.getPageToken().length() > 0);

         return true;
      } catch (Exception var7) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00004"));
         logger.log(Level.INFO, "Problem while connecting Google domain. {0} ", var7.getMessage());
         logger.log(Level.INFO, "Exception :: ", (Throwable)var7);
         throw new GoogleException((String)this.status.get("eSTATUS"));
      }
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = new JSONObject();
      this.host.put("USER_NAME", (String)details.get("USER_NAME"));
      if (details.has("P12_KEY")) {
         this.host.put("P12_KEY", (String)details.get("P12_KEY"));
      }

      if (details.has("APP_CONFIG_ID")) {
         this.host.put("APP_CONFIG_ID", (String)details.get("APP_CONFIG_ID"));
      }

      if (details.has("PARAMS")) {
         JSONObject parameter = details.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            this.host.put(pName, (String)parameter.get(pName));
         }
      } else {
         this.host.put("SERVICE_ACC_EMAIL", (String)details.get("SERVICE_ACC_EMAIL"));
      }

      return this.host;
   }

   public void passwordOps(JSONObject details) throws Exception {
      try {
         String userEmail = this.getUserDetails(details).optString("Email", null);
         Directory service = new com.google.api.services.admin.directory.Directory.Builder(this.httpTransport, this.jFactory, this.credential)
            .setApplicationName("PASSWORD_SYNC")
            .build();
         User googleuser = new User();
         googleuser.set("password", (String)details.get("NEW_PASSWORD"));
         Update grequest = service.users().update(userEmail, googleuser);
         grequest.execute();
         this.status.put("sSTATUS", "idm.nonad.pwdsync.google." + this.operation + "_success");
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var6);
         this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.google.reset_internal_error"));
      }
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      this.operation = "password_reset";
      this.passwordOps(details);
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.operation = "password_change";
      this.passwordOps(details);
   }

   @Override
   public JSONObject getUserDetails(JSONObject details) throws Exception {
      try {
         try {
            this.openConnection(details);
         } catch (GeneralSecurityException var9) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var9);
         } catch (URISyntaxException var10) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var10);
         } catch (GoogleException var11) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var11);
         }

         String mappedUserValue = (String)details.get("END_USER_NAME");
         String appAttribName = (String)details.get("MAPPED_APP_ATTRIBUTE");
         Boolean isAutoLinked = details.optBoolean("IS_AUTO_LINKING_ENABLED");
         if (!isAutoLinked && !StrUtil.isValidEmailID(mappedUserValue)) {
            mappedUserValue = mappedUserValue + "@" + (String)details.get("DOMAIN_NAME");
         }

         logger.log(Level.INFO, "Mapped Attribute name for the provider is {0}", appAttribName);
         mappedUserValue = mappedUserValue.replaceAll("\\\\", "\\\\\\\\");
         mappedUserValue = mappedUserValue.replaceAll("'", "\\\\'");
         Directory service = new com.google.api.services.admin.directory.Directory.Builder(this.httpTransport, this.jFactory, this.credential)
            .setApplicationName("PASSWORD_SYNC")
            .build();
         Users result = (Users)service.users().list().setCustomer("my_customer").setQuery(appAttribName + "='" + mappedUserValue + "'").execute();
         List<User> users = result.getUsers();
         if (users != null && users.size() != 0) {
            if (users.size() <= 1) {
               JSONObject userDetails = new JSONObject();
               userDetails.put("Email", users.get(0).getPrimaryEmail());
               return userDetails;
            }

            this.status.put("eSTATUS", "idm.nonad.pwdsync.google.multiple_users_found");
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.google.user_not_avil");
         }
      } catch (Exception var12) {
         if (this.status.has("eSTATUS") && this.status.optString("eSTATUS", null).contains("ERROR_KEY")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.google.configuration_outdated");
         }

         logger.log(Level.INFO, "Exception :: ", (Throwable)var12);
      }

      throw new GoogleException(this.status.optString("eSTATUS", "idm.nonad.pwdsync.salesforce.reset.internal_error"));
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
         return true;
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var3);
         this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.google.invalid_credential"));
         if (var3.getMessage().equalsIgnoreCase("INVALID_PROXY_SETTINGS")) {
            this.status.put("eSTATUS", "idm.iamapps.pwdsync.error.proxy_error_message");
         }

         throw new GoogleException((String)this.status.get("eSTATUS"));
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
