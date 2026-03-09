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
import com.google.api.client.util.Base64;
import com.google.api.client.util.SecurityUtils;
import com.google.api.services.admin.directory.Directory;
import com.google.api.services.admin.directory.model.User;
import com.google.api.services.admin.directory.model.Users;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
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

public class GoogleAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   public static String authMode = "OTPVerification";
   private JSONObject host = null;
   private JSONObject status = new JSONObject();
   private HttpTransport httpTransport;
   private JacksonFactory jFactory;
   private GoogleCredential credential;
   public String basePath = System.getProperty("user.dir") + File.separator;

   private void openConnection(JSONObject details) throws Exception {
      String APPLICATION_NAME = "IAM_AUTHENTICATE";
      String SERVICE_ACCOUNT_EMAIL = (String)details.get("SERVICE_ACC_EMAIL");
      String SERVICE_ACCOUNT_USER = (String)details.get("USER_NAME");
      this.httpTransport = new NetHttpTransport();
      this.jFactory = new JacksonFactory();

      try {
         InputStream inputStream = null;
         if (details.has("P12_KEY")) {
            inputStream = new ByteArrayInputStream(getDecodedBytesFromEncodedBinaryURLString(details.optString("P12_KEY", null)));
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

   private HttpRequestInitializer setHttpTimeout(final HttpRequestInitializer requestInitializer) {
      return new HttpRequestInitializer() {
         public void initialize(HttpRequest httpRequest) throws IOException {
            requestInitializer.initialize(httpRequest);
            httpRequest.setConnectTimeout(1800000);
            httpRequest.setReadTimeout(1800000);
         }
      };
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
         this.host.put("APP_CONFIG_ID", String.valueOf((Long)details.get("APP_CONFIG_ID")));
      }

      if (details.has("PARAMS")) {
         JSONObject parameter = details.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            this.host.put(pName, parameter.get(pName));
         }
      } else {
         this.host.put("SERVICE_ACC_EMAIL", (String)details.get("SERVICE_ACC_EMAIL"));
      }

      return this.host;
   }

   public static byte[] getDecodedBytesFromEncodedBinaryURLString(String binaryString) {
      String encodingPrefix = "base64,";
      int contentStartIndex = binaryString.indexOf(encodingPrefix) + encodingPrefix.length();
      return Base64.decodeBase64(binaryString.substring(contentStartIndex));
   }
}
