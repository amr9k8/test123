package com.manageengine.ads.fw.mobile.mobilemanager.client;

import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.mobile.mobilemanager.enrollment.DeviceEnrollHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.ApplicationHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.DeviceHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.PushManager;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.text.MessageFormat;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class AppDeploymentServlet {
   private static volatile AppDeploymentServlet instance = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   private AppDeploymentServlet() {
   }

   public static AppDeploymentServlet getInstance() {
      if (instance == null) {
         synchronized (AppDeploymentServlet.class) {
            if (instance == null) {
               instance = new AppDeploymentServlet();
            }
         }
      }

      return instance;
   }

   public void loadUsers(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!DeviceHandler.isAuthorizedDomains(new JSONArray().put(domainName))) {
            throw new Exception("ads.restapi.error.user_not_authorized_description");
         }

         Hashtable<String, Object> searchProps = DeviceHandler.getSearchParams(request);
         JSONObject userDetails = DeviceHandler.getAllUserDetails(searchProps, request);
         responseObj.put("USER_DETAILS", userDetails);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in loadUsers :" + var7.getMessage(), (Throwable)var7);
         responseObj.put("eSTATUS", var7.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void loadDevices(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!DeviceHandler.isAuthorizedDomains(new JSONArray().put(domainName))) {
            throw new Exception("ads.restapi.error.user_not_authorized_description");
         }

         Hashtable<String, Object> searchProps = DeviceHandler.getSearchParams(request);
         JSONObject deviceDetails = DeviceHandler.getConfiguredDevices(searchProps, request);
         responseObj.put("DEVICE_DETAILS", deviceDetails);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in loadDevices :" + var7.getMessage(), (Throwable)var7);
         responseObj.put("eSTATUS", var7.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void sendNotification(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      JSONObject params = new JSONObject();

      try {
         String domainName = request.getParameter("DOMAIN_NAME") != null ? request.getParameter("DOMAIN_NAME") : "";
         params.put("FEATURE_NAME", "MDM_NOTIFICATION");
         if (!DeviceHandler.isAuthorizedDomains(new JSONArray().put(domainName))) {
            throw new Exception("ads.restapi.error.user_not_authorized_description");
         }

         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         String userGuidString = StrUtil.decodeURIComponent(request.getParameter("USER_GUIDS"));
         JSONArray userArray = new JSONArray(userGuidString);
         String[] userGuids = new String[userArray.length()];

         for (int i = 0; i < userArray.length(); i++) {
            userGuids[i] = userArray.get(i).toString();
         }

         if (IOSProfileConfigHandler.isExternalMDMServerConfigured()) {
            JSONObject profileCount = DeviceHandler.getExternalMDMUsageCount();
            Long usedProfileCount = (Long)profileCount.get("PROFILES_INSTALLED");
            Long maxProfileCount = (Long)profileCount.get("MAX_PROFILE_COUNT");
            if (usedProfileCount + userArray.length() > maxProfileCount) {
               String maxLimitMsg = MessageFormat.format(
                  rb.getString("ads.configuration.mdm.pushmanager_settings.send_mail_limit_exceeded2"),
                  maxProfileCount - usedProfileCount,
                  usedProfileCount,
                  maxProfileCount
               );
               if (usedProfileCount == 0L) {
                  maxLimitMsg = MessageFormat.format(rb.getString("ads.configuration.mdm.pushmanager_settings.send_mail_limit_exceeded1"), maxProfileCount);
               }

               responseObj = new JSONObject().put("eSTATUS", maxLimitMsg);
            } else {
               JSONObject mdmUserList = DeviceHandler.getUserTokens(userGuids, new JSONObject().put("MDM_USER_LIST", userArray));
               responseObj = DeviceEnrollHandler.sendMailToUsersExternal(userGuids, domainName, mdmUserList, params, rb);
            }
         } else {
            responseObj = DeviceEnrollHandler.sendMailToUsers(userGuids, domainName, params, rb);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in sendNotification :" + var14.getMessage(), (Throwable)var14);
         responseObj.put("eSTATUS", var14.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void pushApp(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONArray deviceArray = new JSONArray(StrUtil.decodeURIComponent(request.getParameter("DEVICE_IDS")));
         String[] selectedDeviceIDs = new String[deviceArray.length()];

         for (int i = 0; i < deviceArray.length(); i++) {
            selectedDeviceIDs[i] = deviceArray.optString(i);
         }

         if (!DeviceHandler.isAuthorizedDomains(DeviceHandler.getUserDomainNameForDevice(selectedDeviceIDs))) {
            throw new Exception("ads.restapi.error.user_not_authorized_description");
         }

         JSONArray selectedApps = new JSONArray(StrUtil.decodeURIComponent(request.getParameter("APP_IDS")));
         String type = request.getParameter("TASK_TYPE");
         if (IOSProfileConfigHandler.isExternalMDMServerConfigured()) {
            String installationIDs = DeviceHandler.getInstallationIDs(selectedDeviceIDs);
            responseObj = PushManager.pushAppExternalMDM(selectedApps, installationIDs);
         } else {
            PushManager.addPendingApps(selectedApps, selectedDeviceIDs, type);
            responseObj = DeviceHandler.pushApps(selectedDeviceIDs);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in pushApp :" + var9.getMessage(), (Throwable)var9);
         responseObj.put("eSTATUS", var9.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void syncAppStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      new JSONObject();

      try {
         JSONObject responseObj = ApplicationHandler.syncAll();
         CommonUtil.setResponseJSON(response, responseObj.toString());
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in syncAppStatus :", (Throwable)var5);
      }
   }
}
