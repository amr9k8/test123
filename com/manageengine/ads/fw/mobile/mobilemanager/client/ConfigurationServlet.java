package com.manageengine.ads.fw.mobile.mobilemanager.client;

import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfiguration;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ConfigurationServlet {
   private static volatile ConfigurationServlet instance = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   private ConfigurationServlet() {
   }

   public static ConfigurationServlet getInstance() {
      if (instance == null) {
         synchronized (ConfigurationServlet.class) {
            if (instance == null) {
               instance = new ConfigurationServlet();
            }
         }
      }

      return instance;
   }

   public void getMDMConfigDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         responseObj = IOSProfileConfiguration.getMDMConfigDetails(request);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getMDMConfigDetails :", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void registerOrganization(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         IOSProfileConfiguration.registerOrganization(request, responseObj);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in registerOrganization :", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void performCSRAction(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String action = request.getParameter("ACTION") != null ? request.getParameter("ACTION") : "";
         switch (action) {
            case "generate":
            case "GENERATE":
               IOSProfileConfiguration.generateCSR(request, responseObj);
               break;
            case "mail_request_sign":
            case "MAIL_REQUEST_SIGN":
               IOSProfileConfiguration.sendCSRMail(request, responseObj);
               break;
            case "auto_sign":
            case "AUTO_SIGN":
               IOSProfileConfiguration.autoSignCSR(request, responseObj);
               break;
            default:
               responseObj.put("eSTATUS", I18N.getInstance().getBundle(request).getString("ads.common.text.unexpected_error"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in performCSRAction :", (Throwable)var7);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void performAPNSAction(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String action = request.getParameter("ACTION") != null ? request.getParameter("ACTION") : "";
         switch (action) {
            case "configure":
            case "CONFIGURE":
               IOSProfileConfiguration.configureAPNs(request, responseObj);
               break;
            case "generate":
            case "GENERATE":
               IOSProfileConfiguration.generateApns(request, responseObj);
               break;
            case "renew":
            case "RENEW":
               IOSProfileConfiguration.renewAPNs(request, responseObj);
               break;
            case "reset":
            case "RESET":
               IOSProfileConfiguration.resetProgress(request, responseObj);
               break;
            case "change_step":
            case "CHANGE_STEP":
               IOSProfileConfiguration.changeToStep(request, responseObj);
               break;
            default:
               responseObj.put("eSTATUS", I18N.getInstance().getBundle(request).getString("ads.common.text.unexpected_error"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in performAPNSAction :", (Throwable)var7);
      }

      CommonUtil.setResponseText(response, "text/plain", responseObj.toString());
   }
}
