package com.manageengine.idmf.fw.util;

import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIConstants;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLUtil;
import com.manageengine.idmf.fw.user.IDMUser;
import com.manageengine.idmf.fw.user.IDMUserInterface;
import java.io.BufferedReader;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Enumeration;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMCommonUtil {
   private static Logger logger = Logger.getLogger(IDMCommonUtil.class.getName());
   private static IDMUserInterface userImpl = IDMAPIFactory.getUserImpl();
   private static final String OAUTH_REDIRECTION_PRIVATE_KEY_PATH = System.getProperty("server.home")
      + File.separator
      + "conf"
      + File.separator
      + "OAuthRedirectionPrivateKey.properties";
   private static String oauthRedirectionPrivateKey = null;
   public static final String CLIENT_IP = "CLIENT_IP";
   public static final String CLIENT_OS = "CLIENT_OS";
   public static final String CLIENT_BROWSER = "CLIENT_BROWSER";
   public static final String CLIENT_DEVICE = "CLIENT_DEVICE";

   public static IDMUser getCurrentUser() {
      return userImpl.getCurrentUser();
   }

   public static long getCurrentUserId() {
      return getCurrentUser().getUserId();
   }

   public static String getCurrentTimeZone() {
      return getTimeZone();
   }

   public static String getCurrentTimeFormat() {
      return getTimeFormat();
   }

   public static String getCurrentDateTimeFormat() {
      return getDateTimeFormat();
   }

   public static String getCurrentDateFormat() {
      return getDateFormat();
   }

   public static JSONObject getI18NKeys() throws Exception {
      JSONObject I18NKeys = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      Enumeration keys = rb.getKeys();

      while (keys.hasMoreElements()) {
         String key = (String)keys.nextElement();
         I18NKeys.put(key, rb.getString(key));
      }

      return I18NKeys;
   }

   public static boolean isBaseErrorObjectSet(JSONArray errArr) {
      try {
         for (int i = 0; i < errArr.length(); i++) {
            JSONObject errObj = errArr.getJSONObject(i);
            String path = errObj.getJSONObject("source").getString("pointer");
            if (path.equalsIgnoreCase(JSONAPIConstants.DATA_PATH)) {
               return true;
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Error while checking for base error object :: ", (Throwable)var4);
      }

      return false;
   }

   public static String getOAuthRedirectionPrivateKey() {
      return oauthRedirectionPrivateKey;
   }

   public static String encodePSParam(String paramValue) {
      return "([System.Text.Encoding]::Utf8.GetString([System.Convert]::FromBase64String(\"" + SSOSAMLUtil.base64Encode(paramValue) + "\")))";
   }

   public static String getRequestURI(HttpServletRequest request) {
      String uri = request.getRequestURI();
      String contextPath = request.getContextPath();
      if (contextPath != null && !contextPath.isEmpty()) {
         uri = uri.substring(contextPath.length());
      }

      return uri;
   }

   public static String getNormalizedURI(String requestURI) {
      requestURI = requestURI.replaceAll("//", "/");
      if (requestURI.indexOf(92) >= 0) {
         requestURI = requestURI.replace('\\', '/');
      }

      while (true) {
         int index = requestURI.indexOf("/../");
         if (index < 0) {
            return requestURI;
         }

         if (index == 0) {
            return null;
         }

         int index2 = requestURI.lastIndexOf(47, index - 1);
         requestURI = requestURI.substring(0, index2) + requestURI.substring(index + 3);
      }
   }

   public static JSONObject convertRequestToJSON(HttpServletRequest request) {
      StringBuffer jsonContent = new StringBuffer();

      try {
         BufferedReader reader = request.getReader();

         String line;
         while ((line = reader.readLine()) != null) {
            jsonContent.append(line);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while processing request : " + var4.getMessage(), (Throwable)var4);
      }

      return jsonContent.length() > 0 ? new JSONObject(jsonContent.toString()) : new JSONObject();
   }

   public static String convertDateToTimeZone(long timestamp) {
      return convertDateToTimeZone(timestamp, "DATE_TIME_FORMAT");
   }

   public static String convertDateToTimeZone(long timestamp, String type) {
      Date date = new Date(timestamp);
      String format = getDateTimeFormat(type);
      String timeZone = getTimeZone();
      SimpleDateFormat sdf = new SimpleDateFormat(format);
      sdf.setTimeZone(TimeZone.getTimeZone(timeZone));
      return sdf.format(date);
   }

   public static String getTimeZone() {
      JSONObject jsonObject = PersonalizeUtil.getPersonalizeSettings(UserHandler.getUserId());
      return jsonObject.getString("TIME_ZONE");
   }

   public static String getDateFormat() {
      return getDateTimeFormat("DATE");
   }

   public static String getTimeFormat() {
      return getDateTimeFormat("TIME");
   }

   public static String getDateTimeFormat() {
      return getDateTimeFormat("DATE_TIME_FORMAT");
   }

   public static String getDateTimeFormat(String type) {
      JSONObject formatJson = PersonalizeUtil.getPersonalizeSettings(UserHandler.getUserId());
      String format = formatJson.getString("DATE_TIME_FORMAT");
      switch (type) {
         case "DATE":
            format = format.contains("H") ? format.substring(0, format.indexOf("H") - 1) : format.substring(0, format.indexOf("h") - 1);
            break;
         case "TIME":
            format = format.contains("H") ? format.substring(format.indexOf("H")) : format.substring(format.indexOf("h"));
      }

      return format;
   }

   static {
      logger.log(Level.INFO, "Loading OAuth redirection Private key from {0}", OAUTH_REDIRECTION_PRIVATE_KEY_PATH);
      File keyFile = new File(OAUTH_REDIRECTION_PRIVATE_KEY_PATH);
      if (keyFile.exists()) {
         oauthRedirectionPrivateKey = FileUtil.getFileContent(keyFile, null);
      } else {
         logger.log(Level.SEVERE, "OAuth redirection Private key file is not found in {0}", OAUTH_REDIRECTION_PRIVATE_KEY_PATH);
      }
   }
}
