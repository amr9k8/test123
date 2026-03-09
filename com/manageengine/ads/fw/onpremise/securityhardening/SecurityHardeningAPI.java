package com.manageengine.ads.fw.onpremise.securityhardening;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class SecurityHardeningAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile SecurityHardeningAPI instance = null;

   public static SecurityHardeningAPI getInstance() {
      if (instance == null) {
         synchronized (SecurityHardeningAPI.class) {
            if (instance == null) {
               instance = new SecurityHardeningAPI();
            }
         }
      }

      return instance;
   }

   private SecurityHardeningAPI() {
   }

   public String getSecuritySettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject securitySettings = SecurityHardeningHandler.getSecuritySettings(request);
         securitySettings.put("PRODUCT_NAME", CommonUtil.getProductName());
         securitySettings.put("PRODUCT_DISPLAY_NAME", CommonUtil.getProductDisplayName());
         CommonUtil.setResponseJSON(response, securitySettings.toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return null;
   }

   public String getSecurityScore(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject();
         HttpSession session = request.getSession();
         if (session.getAttribute("securityAlertShown") == null) {
            session.setAttribute("securityAlertShown", "true");
            params.put("IS_ALERT_SHOWN", false);
            JSONObject securitySettings = SecurityHardeningHandler.getSecuritySettings(request);
            params.put("SECURE_PERCENTAGE", securitySettings.optInt("SECURE_PERCENTAGE"));
            params.put("IS_MANDATORY_SECURITY_SETTINGS_CONFIGURED", securitySettings.optBoolean("IS_MANDATORY_SECURITY_SETTINGS_CONFIGURED"));
            params.put("SHOW_SECURITY_HARDENING_ALERTS", securitySettings.optBoolean("SHOW_SECURITY_HARDENING_ALERTS"));
            params.put("IS_ADMIN", UserHandler.isAdmin());
            params.put("IS_LICENSED_USER", LicenseHandler.isLicensePurchased());
            params.put("PRODUCT_DISPLAY_NAME", CommonUtil.getProductDisplayName());
         } else {
            params.put("IS_ALERT_SHOWN", true);
         }

         CommonUtil.setResponseJSON(response, params.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String updateAlertOption(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         String paramValue = "true";
         Boolean showSecurityHardeningAlert = Boolean.valueOf(request.getParameter("ENABLE_SECURITY_HARDENING_ALERT"));
         if (!showSecurityHardeningAlert) {
            paramValue = "false";
         }

         JSONObject e = SecurityHardeningHandler.updateSecurityHardeningParam("SHOW_SECURITY_HARDENING_ALERTS", paramValue);
         CommonUtil.setResponseJSON(response, e.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String getSecurityAdvisoryVerificationStatus(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         JSONObject status = SecurityAdvisoryHandler.getEmailVerificationStatus();
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(status.optInt("STATUS_CODE", 0)));
         Iterator<String> keys = status.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            responseBuilder.addKeyPair(key, status.get(key));
         }

         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return null;
   }

   public String updateSecurityAdvisory(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         JSONObject status = SecurityAdvisoryHandler.addOrUpdateSecurityAdvisoryData(request);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(status.optInt("STATUS_CODE", 0)));
         if (status.has("CUSTOM_MSG")) {
            responseBuilder.setCustomStatusMsg(status.getString("CUSTOM_MSG"));
         } else if (status.optBoolean("SHOW_SECURITY_ADVISORY_LINK")) {
            responseBuilder.setCustomStatusMsg("ads.admin.product_settings.securityhardening.security_advisory.configure_failed_with_sec_adv_link");
         }

         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public String resendSecurityAdvisorySubscriptionMail(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         JSONObject status = SecurityAdvisoryHandler.resendSecurityAdvisorySubscriptionMail();
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(status.optInt("STATUS_CODE", 0)));
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }
}
