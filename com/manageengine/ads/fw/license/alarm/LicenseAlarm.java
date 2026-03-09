package com.manageengine.ads.fw.license.alarm;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LicenseAlarm {
   static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject evaluateTask() {
      JSONObject status = new JSONObject();

      try {
         status = LicenseExpiryAlarm.constructMail();
         if (!status.getBoolean("IS_MAIL_SENT")) {
            LicenseUsageAlarm.constructMail();
         }
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
      }

      return status;
   }
}
