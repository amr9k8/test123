package com.manageengine.ads.fw.captcha;

import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class CaptchaAPI {
   public static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile CaptchaAPI instance = null;

   private CaptchaAPI() {
   }

   public static CaptchaAPI getInstance() {
      if (instance == null) {
         synchronized (CaptchaAPI.class) {
            if (instance == null) {
               instance = new CaptchaAPI();
            }
         }
      }

      return instance;
   }

   public String getCaptchaSettings(HttpServletRequest request, HttpServletResponse response) {
      CommonUtil.setResponseText(response, CaptchaHandler.getLogonCaptchaSettings().toString());
      return null;
   }

   public String updateCaptchaSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         String captchaParam = request.getParameter("captchaDetails") != null ? request.getParameter("captchaDetails") : new JSONObject().toString();
         JSONObject captchaDetails = new JSONObject(captchaParam);
         CommonUtil.setResponseText(response, CaptchaHandler.updateLogonCaptchaSettings(captchaDetails).toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while parsing captchaDetails: ", (Throwable)var5);
      }

      return null;
   }
}
