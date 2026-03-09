package com.manageengine.ads.fw.authentication;

import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class AuthConfigAPI {
   public static Logger logger = Logger.getLogger("ASDLogger");
   private static volatile AuthConfigAPI instance = null;

   private AuthConfigAPI() {
   }

   public static AuthConfigAPI getInstance() {
      if (instance == null) {
         synchronized (AuthConfigAPI.class) {
            if (instance == null) {
               instance = new AuthConfigAPI();
            }
         }
      }

      return instance;
   }

   public String getBlockUserSettings(HttpServletRequest request, HttpServletResponse response) {
      CommonUtil.setResponseText(response, AuthConfigHandler.getBlockUserSettings().toString());
      return null;
   }

   public String updateBlockUserSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         String blockUserParam = request.getParameter("blockUserDetails") != null ? request.getParameter("blockUserDetails") : new JSONObject().toString();
         JSONObject blockUserDetails = new JSONObject(blockUserParam);
         CommonUtil.setResponseText(response, AuthConfigHandler.updateBlockUserSettings(blockUserDetails).toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while parsing captchaDetails: ", (Throwable)var5);
      }

      return null;
   }
}
