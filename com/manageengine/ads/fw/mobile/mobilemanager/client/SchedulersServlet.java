package com.manageengine.ads.fw.mobile.mobilemanager.client;

import com.manageengine.ads.fw.mobile.mobilemanager.mdm.DeviceHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SchedulersServlet {
   private static volatile SchedulersServlet instance = null;
   private static Logger logger = Logger.getLogger("ADSLogger");

   private SchedulersServlet() {
   }

   public static SchedulersServlet getInstance() {
      if (instance == null) {
         synchronized (SchedulersServlet.class) {
            if (instance == null) {
               instance = new SchedulersServlet();
            }
         }
      }

      return instance;
   }

   public void getSchedulerDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         boolean isMDMConfigured = IOSProfileConfigHandler.isMPMConfigured();
         if (isMDMConfigured) {
            responseObj = DeviceHandler.getMDMDSInstance().getSchedulerDetails(request);
            responseObj.put("IS_EXTERNAL_MDM", IOSProfileConfigHandler.isExternalMDMServerConfigured());
         }

         responseObj.put("IS_MDM_CONFIGURED", isMDMConfigured);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getMDMSchedulers :", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void saveSchedulerDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         responseObj = DeviceHandler.getMDMDSInstance().saveSchedulerDetails(request);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in saveSchedulerDetails :", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void enableDisableScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         responseObj = DeviceHandler.getMDMDSInstance().enableDisableScheduler(request);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getMDMSchedulers :", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }
}
