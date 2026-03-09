package com.manageengine.ads.fw.captcha;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CaptchaHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getLogonCaptchaSettings() {
      JSONObject captchaSettings = new JSONObject();

      try {
         DataObject logonDO = CommonUtil.getPersistence().get("ADSLogonCaptchaSettings", (Criteria)null);
         if (!logonDO.isEmpty()) {
            captchaSettings = JSONUtil.getTableFirstRowAsJSON(logonDO, "ADSLogonCaptchaSettings");
            DataObject paramDO = CommonUtil.getPersistence().get("ADSCaptchaParams", (Criteria)null);
            JSONObject captchaParams = JSONUtil.getTableDataAsJSON(paramDO, "ADSCaptchaParams", "PARAM_NAME");
            Iterator<?> keys = captchaParams.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               captchaSettings.put(key, captchaParams.optString(key.trim(), null));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception while getting captcha settings", (Throwable)var6);
      }

      return captchaSettings;
   }

   public static JSONObject updateLogonCaptchaSettings(JSONObject captchaDetails) {
      JSONObject status = new JSONObject();

      try {
         if (captchaDetails.length() != 0) {
            int maxInvalidLogin = captchaDetails.has("CAPTCHA_LIMIT") && !captchaDetails.optString("CAPTCHA_LIMIT").equals("")
               ? Integer.valueOf(captchaDetails.optString("CAPTCHA_LIMIT", null))
               : 0;
            int resetTime = captchaDetails.has("CAPTCHA_RESET") && !captchaDetails.optString("CAPTCHA_RESET").equals("")
               ? Integer.valueOf(captchaDetails.optString("CAPTCHA_RESET", null))
               : 0;
            CaptchaUtil.setLogonCaptchaSettings(captchaDetails.getBoolean("IS_COUNTER_ENABLED"), maxInvalidLogin, resetTime);
            JSONObject captchaParams = captchaDetails.getJSONObject("CAPTCHA_PARAMS");
            if (captchaParams.length() != 0) {
               Iterator<?> keys = captchaParams.keys();

               while (keys.hasNext()) {
                  String key = (String)keys.next();
                  CaptchaUtil.setCaptchaParam(key.trim(), captchaParams.optString(key.trim(), null));
               }
            }

            status.put("sSTATUS", "ads.admin.logon.captcha.settings.success");
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while setting logon captcha settings: ", (Throwable)var7);
      }

      return status;
   }
}
