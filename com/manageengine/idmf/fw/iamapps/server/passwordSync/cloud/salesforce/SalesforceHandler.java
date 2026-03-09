package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.salesforce;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SalesforceHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private final RestAPI apiHandler = new RestAPI();
   private JSONObject host;
   private JSONObject status;
   public static String accessToken;
   public static String instanceURL;
   SalesforceAuthentication sauth = new SalesforceAuthentication();

   public SalesforceHandler() {
      this.host = null;
      this.status = new JSONObject();
   }

   void openConnection(JSONObject host) throws Exception {
      try {
         this.host = host;
         String response = "";
         String clientId = (String)host.get("CLIENT_ID");
         String clientSecret = (String)host.get("CLIENT_SECRET");
         String email = (String)host.get("USER_NAME");
         String password = (String)host.get("PASSWORD") + host.optString("SECURITY_KEY", null);
         System.setProperty("https.protocols", "TLSv1,TLSv1.1,TLSv1.2");
         String endPoint = "https://login.salesforce.com/services/oauth2/token";
         Properties sForceDetails = new Properties();
         sForceDetails.put("url", endPoint);
         sForceDetails.put("method", "post");
         sForceDetails.put("grant_type", "password");
         sForceDetails.put("client_id", clientId);
         sForceDetails.put("client_secret", clientSecret);
         sForceDetails.put("username", email);
         sForceDetails.put("password", password);
         sForceDetails.put("IS_EXTERNAL_API", true);

         try {
            this.apiHandler.execute(new StringBuilder(endPoint), sForceDetails);
            response = this.apiHandler.getResponseText();
            logger.log(Level.INFO, "Response from Salesforce API - {0} url {1}", new Object[]{response, endPoint});
         } catch (ServletException var13) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var13);
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00029"));
         }

         if (response.contains("invalid") || response.contains("expired")) {
            logger.log(Level.INFO, "Invalid grant (or) token");
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00029"));
         } else if (!response.contains("access_token")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00029"));
         }

         accessToken = this.getTokenInfo(response, "access_token");
         instanceURL = this.getTokenInfo(response, "instance_url");
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var14);

         try {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00029"));
         } catch (JSONException var12) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var12);
         }

         throw new SalesForceException((String)this.status.get("eSTATUS"));
      }
   }

   private JSONObject getHostInfo(JSONObject details) throws Exception {
      this.host = new JSONObject();
      this.host.put("USER_NAME", (String)details.get("USER_NAME"));
      this.host.put("PASSWORD", (String)details.get("PASSWORD"));
      if (details.has("PARAMS")) {
         JSONObject parameter = details.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            this.host.put(pName, (String)parameter.get(pName));
         }
      } else {
         this.host.put("SECURITY_KEY", (String)details.get("SECURITY_KEY"));
         this.host.put("CLIENT_ID", (String)details.get("CLIENT_ID"));
         this.host.put("CLIENT_SECRET", (String)details.get("CLIENT_SECRET"));
      }

      return this.host;
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      return this.sauth.authenticate(details);
   }

   private String getUserName(String userName, String domain) {
      if (!StrUtil.isValidEmailID(userName)) {
         userName = userName.trim() + "@" + domain.trim();
      }

      return userName.trim();
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      try {
         JSONObject userDetails = this.getUserDetails(details);
         String userId = userDetails.length() > 0 ? userDetails.optString("Id", null) : "";
         String userNewPassword = details.optString("NEW_PASSWORD", null);
         JSONObject update = new JSONObject();
         update.put("NewPassword", userNewPassword);
         Properties sForceHeader = new Properties();
         sForceHeader.put("Authorization", "OAuth " + accessToken);
         sForceHeader.put("Content-Type", "application/json");
         String endPoint = instanceURL + "/services/data/v64.0/sobjects/User/" + userId + "/password";
         Properties sForceDetails = new Properties();
         sForceDetails.put("url", endPoint);
         sForceDetails.put("method", "post");
         sForceDetails.put("header", sForceHeader);
         sForceDetails.put("rawPayLoad", update.toString());
         sForceDetails.put("IS_EXTERNAL_API", true);

         JSONArray response;
         try {
            this.apiHandler.execute(new StringBuilder(endPoint), sForceDetails);
            response = new JSONArray(this.apiHandler.getResponseText());
            logger.log(Level.INFO, "Response from Salesforce API - {0} url {1}", new Object[]{response, endPoint});
         } catch (Exception var12) {
            response = new JSONArray();
         }

         JSONObject result = new JSONObject();
         if (response.length() >= 1) {
            result = response.getJSONObject(0);
         }

         if (result.has("errorCode")) {
            String errorCode = result.optString("errorCode", null);
            if (errorCode.equals("NOT_FOUND")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.salesforce.user_not_found");
            } else if (errorCode.equals("INVALID_NEW_PASSWORD")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.salesforce.complexity_mismatch");
            } else if (errorCode.equals("INVALID_SESSION_ID")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.salesforce.change.inactive_account");
            } else if (errorCode.equals("UNKNOWN_EXCEPTION") && result.optString("message", null).contains("repeated")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.salesforce.invalid_old_password");
            } else {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.salesforce.reset.internal_error");
            }
         } else {
            this.status.put("sSTATUS", "idm.nonad.pwdsync.salesforce.password_reset_success");
         }
      } catch (Exception var13) {
         this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.salesforce.reset.internal_error"));
         logger.log(Level.INFO, "Exception :: ", (Throwable)var13);
      }
   }

   @Override
   public JSONObject getUserDetails(JSONObject details) throws Exception {
      try {
         this.openConnection(this.getHostInfo(details));
         String mappedUserValue = (String)details.get("END_USER_NAME");
         String appAttribName = (String)details.get("MAPPED_APP_ATTRIBUTE");
         Boolean isAutoLinked = details.optBoolean("IS_AUTO_LINKING_ENABLED");
         if (!isAutoLinked) {
            mappedUserValue = this.getUserName(mappedUserValue, (String)details.get("DOMAIN_NAME"));
         }

         logger.log(Level.INFO, "Mapped Attribute name for the provider is::{0} ", appAttribName);
         Properties sForceHeader = new Properties();
         sForceHeader.put("Authorization", "OAuth " + accessToken);
         String url = instanceURL + "/services/data/v64.0/query";
         Properties sForceDetails = new Properties();
         sForceDetails.put("url", url);
         sForceDetails.put("method", "get");
         sForceDetails.put("header", sForceHeader);
         mappedUserValue = mappedUserValue.replaceAll("\\\\", "\\\\\\\\");
         mappedUserValue = mappedUserValue.replaceAll("'", "\\\\'");
         String query = "SELECT Name, Id, Username, Email, EmployeeNumber from User where " + appAttribName + "='" + mappedUserValue + "'";
         query = URLEncoder.encode(query, "UTF-8");
         sForceDetails.put("q", query);
         sForceDetails.put("IS_EXTERNAL_API", true);
         this.apiHandler.execute(new StringBuilder(url), sForceDetails, true);
         String response = this.apiHandler.getResponseText();
         logger.log(Level.INFO, "Response from Salesforce API - {0} url {1}", new Object[]{response, url});
         JSONObject temp = new JSONObject(response);
         JSONArray authResponse = new JSONArray(temp.optString("records", null));
         int responseData = authResponse.length();
         if (responseData == 1) {
            JSONObject userDetails = authResponse.getJSONObject(0);
            logger.log(Level.INFO, "Getting user ID for {0} ID is {1}", new Object[]{mappedUserValue, userDetails.optString("Id", null)});
            return userDetails;
         }

         if (responseData > 1) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.salesforce.multiple_accounts_matched");
         } else if (responseData == 0) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.salesforce.user_not_found");
         }
      } catch (Exception var14) {
         if (this.status.has("eSTATUS") && this.status.optString("eSTATUS", null).contains("ERROR_KEY")) {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.salesforce.configuration_outdated");
         }

         logger.log(Level.INFO, "Exception :: ", (Throwable)var14);
      }

      throw new SalesForceException(this.status.optString("eSTATUS", "idm.nonad.pwdsync.salesforce.reset.internal_error"));
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.resetPassword(details);
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      try {
         this.setProxySettings();
         this.host = details;
         return true;
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var3);
         this.status.put("eSTATUS", this.status.optString("eSTATUS", "idm.nonad.pwdsync.salesforce.invalid_credential"));
         if (var3.getMessage().equalsIgnoreCase("INVALID_PROXY_SETTINGS")) {
            this.status.put("eSTATUS", "idm.iamapps.pwdsync.error.proxy_error_message");
         }

         throw new SalesForceException((String)this.status.get("eSTATUS"));
      }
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

   String getTokenInfo(String response, String info) throws JSONException {
      JSONObject httpResponse = new JSONObject(response);
      return httpResponse.optString(info);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }
}
