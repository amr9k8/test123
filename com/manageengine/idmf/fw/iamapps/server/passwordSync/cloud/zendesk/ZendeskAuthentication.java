package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.zendesk;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class ZendeskAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private JSONObject host;
   private JSONObject status;
   URL url;
   HttpURLConnection huc;
   private String domain;
   private String email;
   private String domainName;
   private String stringUrl;
   private String clientId;
   private String clientSecret;
   public static String authMode = "FormVerification";
   public static String accessToken;
   boolean userPassGrantType = true;
   int start;
   int end;
   long userId;

   public ZendeskAuthentication() {
      this.host = null;
      this.status = new JSONObject();
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      logger.log(Level.INFO, "entering zendesk auth handler");

      try {
         this.host = details;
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
         } else {
            this.end = this.domain.length();
         }

         this.domainName = this.domain.substring(this.start, this.end);
         this.email = this.getUserName(this.email, this.domainName);
         this.stringUrl = "https://" + this.domainName + ".zendesk.com/api/v2/users.json";
         if (details.has("CLIENT_ID")) {
            this.userPassGrantType = false;
            this.clientId = (String)details.get("CLIENT_ID");
            this.clientSecret = (String)details.get("CLIENT_SECRET");
            this.stringUrl = "https://"
               + this.domainName
               + ".zendesk.com/oauth/tokens?client_id="
               + this.clientId
               + "&client_secret="
               + this.clientSecret
               + "&scope=read&grant_type=client_credentials";
         }

         this.url = new URL(this.stringUrl);
         HttpURLConnection uc = (HttpURLConnection)this.url.openConnection();
         String userpass = this.email + ":" + admin_pass;
         String basicAuth = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
         if (!this.userPassGrantType) {
            uc.setRequestMethod("POST");
         } else {
            uc.setRequestProperty("Authorization", basicAuth);
         }

         BufferedReader in = new BufferedReader(new InputStreamReader(uc.getInputStream()));
         String inputLine = "";
         if (this.userPassGrantType) {
            while ((inputLine = in.readLine()) != null) {
               int s = inputLine.indexOf("id");
               int e = inputLine.indexOf(",", s + 4);
               String uId = inputLine.substring(s + 4, e);
               this.userId = Long.parseLong(uId);
            }
         } else {
            String inputline;
            while ((inputline = in.readLine()) != null) {
               inputLine = inputLine + inputline;
            }

            accessToken = new JSONObject(inputLine).optString("access_token", null);
         }

         in.close();
         return true;
      } catch (MalformedURLException var13) {
         Logger.getLogger("IDMFLogger").log(Level.SEVERE, null, var13);
      } catch (FileNotFoundException var14) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00006"));
      } catch (NumberFormatException var15) {
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00007"));
      } catch (IOException var16) {
         String error = var16.getMessage();
         String response = "";
         if (error.contains("proxy")) {
            response = "405";
         } else {
            int st = error.indexOf("response code:");
            st += 15;
            int end = error.indexOf("for URL");
            end--;

            try {
               response = error.substring(st, end);
            } catch (Exception var12) {
               this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
            }
         }

         if (response.equalsIgnoreCase("401")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00007"));
         } else if (response.equalsIgnoreCase("403")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00008"));
         } else if (response.equalsIgnoreCase("405")) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00005"));
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, "Problem while connecting zendesk domain. [{0}]", var17.getMessage());
         this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00009"));
      }

      throw new ZendeskException((String)this.status.get("eSTATUS"));
   }

   public String getUserName(String mail, String domain) {
      boolean validEmail = StrUtil.isValidEmailID(mail);
      if (!validEmail) {
         mail = mail + "@" + domain;
      }

      return mail;
   }
}
