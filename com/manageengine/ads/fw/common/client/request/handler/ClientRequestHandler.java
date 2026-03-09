package com.manageengine.ads.fw.common.client.request.handler;

import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Locale;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ClientRequestHandler {
   protected HttpServletRequest request = null;
   protected HttpServletResponse response = null;
   protected Long loginID = null;
   protected Long userID = null;
   protected Long viewID = -1L;
   protected Locale locale = null;
   protected TimeZone timeZone = null;
   protected String dateFormat = null;
   private static String urlEncoding = "UTF-8";
   private static final String[] DEFAULT_ENCRYPTEDFIELDS = new String[]{
      "USERNAME", "PASSWORD", "PORT", "ACCESS_KEY", "SECRET_KEY", "ACCESS_TOKEN", "CLIENT_KEY", "SSH_PRIVATE_KEY_PASSPHRASE"
   };
   private static final Logger LOGGER = Logger.getLogger(ClientRequestHandler.class.getName());

   public ClientRequestHandler() {
      this.locale = I18NUtil.getDefaultLocale();
      this.userID = UserHandler.getUserId();
      this.loginID = UserHandler.getLoginId();

      try {
         JSONObject dateTimeFormat = PersonalizeUtil.getDateTimeFormat(this.userID, this.locale);
         this.dateFormat = dateTimeFormat.optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss");
         this.timeZone = dateTimeFormat.has("TIME_ZONE_STRING") ? TimeZone.getTimeZone(dateTimeFormat.getString("TIME_ZONE_STRING")) : TimeZone.getDefault();
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, "Exception occurred ", (Throwable)var2);
      }
   }

   public ClientRequestHandler(HttpServletRequest request, HttpServletResponse response) {
      this.request = request;
      this.response = response;
      this.init();
   }

   private void init() {
      try {
         Locale locale = I18NUtil.getLocale(this.request);
         this.locale = locale != null ? locale : this.request.getLocale();
      } catch (Exception var6) {
         this.locale = this.request.getLocale();
      }

      this.userID = UserHandler.getUserId();
      this.loginID = UserHandler.getLoginId();

      try {
         this.dateFormat = PersonalizeUtil.getDateTimeFormat(this.userID, this.request).optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception thrown: ", (Throwable)var5);
      }

      if (this.request.getParameter("clientTimeZoneID") != null) {
         this.timeZone = TimeZone.getTimeZone(this.request.getParameter("clientTimeZoneID"));
      } else if (this.getRequestParameter("params") == null && this.getRequestParameter("request") == null) {
         if (PersonalizeUtil.getDateTimeFormat(this.userID, this.request).has("TIME_ZONE_STRING")) {
            this.timeZone = TimeZone.getTimeZone(PersonalizeUtil.getDateTimeFormat(this.userID, this.request).optString("TIME_ZONE_STRING"));
         } else {
            this.timeZone = TimeZone.getDefault();
         }
      } else {
         try {
            this.timeZone = TimeZone.getDefault();
            String paramName = this.getRequestParameter("params") != null ? "params" : "request";
            JSONObject reqJson = new JSONObject(this.getRequestParameter(paramName));
            if (reqJson.has("clientTimeZoneID")) {
               this.timeZone = TimeZone.getTimeZone(reqJson.optString("clientTimeZoneID", null));
            } else {
               String timeZoneString = PersonalizeUtil.getDateTimeFormat(this.userID, this.request).optString("TIME_ZONE_STRING");
               if (!timeZoneString.isEmpty()) {
                  this.timeZone = TimeZone.getTimeZone(timeZoneString);
               }
            }
         } catch (Exception var4) {
            LOGGER.log(Level.FINE, "Time Zone not available in request JSON - ", (Throwable)var4);
         }
      }
   }

   public HttpServletRequest getRequest() {
      return this.request;
   }

   public HttpServletResponse getResponse() {
      return this.response;
   }

   public Long getUserID() {
      return this.userID;
   }

   public Locale getLocale() {
      return this.locale;
   }

   public void setLocale(Locale locale) {
      this.locale = locale;
   }

   public String getRequestParameter(String key) {
      return this.request.getParameter(key);
   }

   public Object getRequestAttribute(String key) {
      return this.request.getAttribute(key);
   }

   public void writeResponse(String responseString) throws IOException {
      this.response.setCharacterEncoding(urlEncoding);
      PrintWriter printWriter = this.response.getWriter();
      printWriter.println(responseString);
   }

   public void setContentType(ResponseType type) {
      if (this.response != null) {
         this.response.setContentType(type.getResponseType());
      }
   }

   public ResponseType getContentType() {
      return ResponseType.get(this.response.getContentType());
   }

   public String decryptRequestParameter(String parameter) {
      String param = this.getRequestParameter(parameter);
      return this.decryptRequestString(param);
   }

   public String decryptRequestString(String parameter) {
      if (parameter != null && !parameter.isEmpty()) {
         try {
            JSONArray sArray = new JSONArray(parameter);
            byte[] barray = new byte[sArray.getInt(0)];

            try {
               int index = 1;

               for (int itr = 0; index < sArray.length(); index += ++itr) {
                  barray[itr] = (byte)sArray.getInt(index);
               }
            } catch (Exception var6) {
               LOGGER.log(Level.SEVERE, "Exception while decrypting result string", (Throwable)var6);
            }

            String encoding = urlEncoding;
            return new String(barray, encoding);
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, "Exception in requested field decryption : ", (Throwable)var7);
         }
      }

      return parameter;
   }

   public void resolveDefaultEncytdFields(JSONObject json, String... others) {
      for (String key : DEFAULT_ENCRYPTEDFIELDS) {
         if (!json.isNull(key)) {
            try {
               json.put(key, this.decryptRequestString(json.optString(key, null)));
            } catch (Exception var9) {
               LOGGER.log(Level.SEVERE, "Exception in default field decryption : ", (Throwable)var9);
            }
         }
      }

      if (others != null) {
         for (String keyx : others) {
            if (!json.isNull(keyx)) {
               try {
                  json.put(keyx, this.decryptRequestString(json.optString(keyx, null)));
               } catch (Exception var8) {
                  LOGGER.log(Level.SEVERE, "Exception in default field decryption : ", (Throwable)var8);
               }
            }
         }
      }

      LOGGER.fine("Completed default field decryption");
   }

   public Long getLoginID() {
      return this.loginID;
   }

   public TimeZone getTimeZone() {
      return this.timeZone;
   }

   public String getDateFormat() {
      return this.dateFormat;
   }

   public void setViewID(Long viewID) {
      this.viewID = viewID;
   }

   public Long getViewID() {
      return this.viewID;
   }
}
