package com.manageengine.ads.fw.version;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class VersionManagerErrorHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String LOWER_VERSION = "00000100";
   public static final String HIGHER_VERSION = "00000200";
   public static final String UNSUPPORTED_VERSION = "00000300";
   public static final String WRONG_COMPONENT = "00000400";

   public static JSONObject getFormattedStatus(String severity, String statusMsg, String errorCode) {
      JSONObject props = new JSONObject();

      try {
         props.put("SEVERITY", severity);
         props.put("STATUS_MESSAGE", statusMsg);
         props.put("ERROR_CODE", errorCode);
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return props;
   }

   public static JSONObject getErrorObject(String errorCode) {
      try {
         if (errorCode.equals("00000100")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.lower_version", "00000100");
         }

         if (errorCode.equals("00000200")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.higher_version", "00000200");
         }

         if (errorCode.equals("00000300")) {
            return getFormattedStatus(
               "ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.unsupported_version", "00000300"
            );
         }

         if (errorCode.equals("00000400")) {
            return getFormattedStatus("ads.admin.integration_settings.severity.severe", "ads.admin.integration_settings.message.wrong_component", "00000400");
         }
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
      }

      return null;
   }
}
