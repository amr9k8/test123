package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.securitycenter.SecurityCenterHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.security.SecurityAlertDataHandlerImpl;
import com.manageengine.adssp.server.util.CommonUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SecurityCenterServlet {
   private static volatile SecurityCenterServlet instance = null;
   private static final Logger LOGGER = Logger.getLogger(SecurityCenterServlet.class.getName());

   public static SecurityCenterServlet getInstance() {
      if (instance == null) {
         synchronized (SecurityCenterServlet.class) {
            if (instance == null) {
               instance = new SecurityCenterServlet();
            }
         }
      }

      return instance;
   }

   public void getProductSecurity(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         boolean isConfigStatusAloneNeeded = requestObject.optBoolean("isLive", false);
         responseObject = SecurityCenterHandler.getSecuritySettings(AuthUtil.getUserCredential().getUserId(), "PRODUCT_SECURITY", isConfigStatusAloneNeeded);
      } catch (ADSSPException var6) {
         LOGGER.log(Level.SEVERE, "::Exception in the getProductSecurity:: " + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "::Exception in the getProductSecurity:: " + var7.getMessage(), (Throwable)var7);
         responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public static void getCustomerContactCollection(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         if (!ADSSPRoleHandler.isDefaultAdmin()) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         SecurityAlertDataHandlerImpl.getCustomerContactCollection(responseObject);
      } catch (ADSSPException var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var4.getMessage(), (Throwable)var4);
         responseObject.put("eSTATUS", var4.getMessage());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var5.getMessage(), (Throwable)var5);
         responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public static void updateCustomerContactCollection(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         if (!ADSSPRoleHandler.isDefaultAdmin()) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         SecurityAlertDataHandlerImpl SecurityAlertDataHandlerImpl = new SecurityAlertDataHandlerImpl();
         SecurityAlertDataHandlerImpl.updateCustomerConfigDetails(requestObject, responseObject);
      } catch (ADSSPException var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var5.getMessage(), (Throwable)var5);
         responseObject.put("eSTATUS", var5.getMessage());
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", "adssp.request.invalid.param.error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public static void sendVerificationNotification(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         SecurityAlertDataHandlerImpl SecurityAlertDataHandlerImpl = new SecurityAlertDataHandlerImpl();
         SecurityAlertDataHandlerImpl.sendVerificationNotification(responseObject);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateCustomerContactCollection::" + var4.getMessage(), (Throwable)var4);
         responseObject.put("eSTATUS", var4.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
