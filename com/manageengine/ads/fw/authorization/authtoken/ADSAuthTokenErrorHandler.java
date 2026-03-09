package com.manageengine.ads.fw.authorization.authtoken;

import com.manageengine.ads.fw.common.api.RestAPIErrorHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSAuthTokenErrorHandler implements RestAPIErrorHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String INVALID_TOKEN = "AT001";
   public static final String INSUFFICIENT_SCOPE = "AT002";
   public static final String METHOD_NOT_ALLOWED = "AT003";
   public static final String INSUFFICIENT_ROLE = "AT004";
   public static final String ACCESS_DENIED = "AT005";

   public Properties getFormattedStatus(String error, String errorDescription) {
      Properties props = new Properties();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         props.put("ERROR", error);
         props.put("ERROR_DESCRIPTION", rb.getString(errorDescription));
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return props;
   }

   @Override
   public Properties getErrorProperties(String errorCode) {
      return this.getErrorProperties(errorCode, null);
   }

   @Override
   public Properties getErrorProperties(String errorCode, Properties params) {
      if (errorCode.equals("AT001")) {
         return this.getFormattedStatus("AT001", "api.restapi.authtoken.error.invalid_token");
      } else if (errorCode.equals("AT002")) {
         return this.getFormattedStatus("AT002", "api.restapi.authtoken.error.insufficient_scope");
      } else if (errorCode.equals("AT003")) {
         return this.getFormattedStatus("AT003", "api.restapi.authtoken.error.method_not_allowed");
      } else if (errorCode.equals("AT004")) {
         return this.getFormattedStatus("AT004", "api.restapi.authtoken.error.insufficient_role");
      } else {
         return errorCode.equals("AT005") ? this.getFormattedStatus("AT005", "api.restapi.authtoken.error.access_denied") : null;
      }
   }

   public static boolean isEquals(String errorCode, String response) {
      if (response == null) {
         return false;
      } else {
         try {
            JSONObject result = new JSONObject(response);
            return result.has("ERROR") && result.optString("ERROR").equals(errorCode);
         } catch (Exception var3) {
            out.log(Level.FINE, "Unable to check response is equal to error code.", (Throwable)var3);
            return false;
         }
      }
   }
}
