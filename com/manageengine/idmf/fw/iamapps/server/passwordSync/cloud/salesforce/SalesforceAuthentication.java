package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.salesforce;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import org.json.JSONException;
import org.json.JSONObject;

public class SalesforceAuthentication implements AuthenticationInterface {
   private final RestAPI apiHandler = new RestAPI();
   private static Logger logger = Logger.getLogger("IDMFLogger");
   public static String authMode = "OTPVerification";
   public static String accessToken;
   public static String instanceURL;
   private JSONObject host = null;
   private JSONObject status = new JSONObject();

   void openConnection(JSONObject host) throws Exception {
      try {
         this.host = host;
         String response = "";
         String clientId = (String)host.get("CLIENT_ID");
         String clientSecret = (String)host.get("CLIENT_SECRET");
         String email = (String)host.get("USER_NAME");
         String password = (String)host.get("PASSWORD") + host.optString("SECURITY_KEY", null);
         String endPoint = "https://login.salesforce.com/services/oauth2/token";
         System.setProperty("https.protocols", "TLSv1,TLSv1.1,TLSv1.2");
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
            logger.log(Level.INFO, "Response from Salesforce API - {0}", response);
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

         if (!this.status.has("eSTATUS")) {
            accessToken = this.getTokenInfo(response, "access_token");
            instanceURL = this.getTokenInfo(response, "instance_url");
            return;
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var14);

         try {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00029"));
         } catch (JSONException var12) {
            logger.log(Level.INFO, "Exception :: ", (Throwable)var12);
         }
      }

      throw new SalesForceException((String)this.status.get("eSTATUS"));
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
   public boolean authenticate(JSONObject details) throws SalesForceException, JSONException {
      try {
         this.openConnection(this.getHostInfo(details));
         return true;
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var3);
         throw new SalesForceException((String)this.status.get("eSTATUS"));
      }
   }

   String getTokenInfo(String response, String info) throws JSONException {
      JSONObject httpResponse = new JSONObject(response);
      return httpResponse.optString(info, null);
   }
}
