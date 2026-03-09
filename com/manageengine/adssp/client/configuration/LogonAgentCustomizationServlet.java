package com.manageengine.adssp.client.configuration;

import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentSchedulerHandler;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.File;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class LogonAgentCustomizationServlet {
   private static Logger logger = Logger.getLogger(LogonAgentCustomizationServlet.class.getName());
   private static String agentLogoPath = "images" + File.separator + "logos" + File.separator;
   private static volatile LogonAgentCustomizationServlet instance = null;

   public static LogonAgentCustomizationServlet getInstance() {
      if (instance == null) {
         synchronized (LogonAgentCustomizationServlet.class) {
            if (instance == null) {
               instance = new LogonAgentCustomizationServlet();
            }
         }
      }

      return instance;
   }

   public void getCustomizationDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = null;

      try {
         responseObject = AgentSchedulerHandler.getCustomProps();
         responseObject.put("IS_GINA_SSPR_LICENSED", LicenseManager.getInstance().isModuleLicensed("GINA_SSPR"));
      } catch (Exception var5) {
         responseObject = new JSONObject();
         responseObject.put("eSTATUS", "ERROR_IN_FETCHING_DATA");
         var5.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setCustomizationDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         File icon = ClientUtil.getFileFromRequest(request, "ICON_FILE");
         String path = null;
         if (icon != null && !icon.getName().isEmpty()) {
            requestObject.put(
               "ICON",
               FileUtil.storeFile(icon, FileUtil.WEBAPP_HOME + File.separator + agentLogoPath, "reset_icon.bmp", WHITE_LISTED_FILE_PATHS.AGENT_CUSTOMIZATION)
            );
            if (!ClusterUtil.isFileUpdateAllowed()) {
               responseObject.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
               CommonUtil.setResponseText(response, responseObject.toString());
               return;
            }
         } else {
            requestObject.remove("ICON");
         }

         if (!LicenseManager.getInstance().isModuleLicensed("GINA_SSPR")) {
            requestObject.remove("SHOW_ADSSP_LINK");
            requestObject.remove("SHOW_ADSSP_TILE");
         }

         if (AgentSchedulerHandler.setCustomProps(requestObject, path)) {
            responseObject.put("sSTATUS", "adssp.common.text.success_update");
         }

         LogonAgentSchedulerHandler.populatecustomGinaTaskForAllDomain();
      } catch (Exception var7) {
         responseObject.put("eSTATUS", "Failed to save settings");
         var7.printStackTrace();
      }

      com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, responseObject);
   }
}
