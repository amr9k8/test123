package com.manageengine.ads.fw.license;

import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LicenseComponents implements LicenseConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static JSONObject components = null;
   public static JSONObject alternateComponents = new JSONObject();

   static {
      try {
         components = CommonUtil.getLicenseComponents();
      } catch (Exception var1) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var1);
      }
   }
}
