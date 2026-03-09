package com.manageengine.adssp.client.admin;

import com.manageengine.ads.fw.ha.HAClusterHandler;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.net.InetAddress;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class HAServlet {
   private static Logger logger = Logger.getLogger(HAServlet.class.getName());
   private static volatile HAServlet instance = null;

   public static HAServlet getInstance() {
      if (instance == null) {
         synchronized (HAServlet.class) {
            if (instance == null) {
               instance = new HAServlet();
            }
         }
      }

      return instance;
   }

   public void getHADetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String productName = request.getParameter("HA_PRODUCT");
         if (productName == null) {
            productName = CommonUtil.getProductName();
         }

         JSONObject HADetails = new JSONObject();
         HADetails.put("HA_SETTINGS", HAHandler.getHASettings(productName));
         HADetails.put("HA_PRODUCTS", HAHandler.getIntegratedProducts());
         HADetails.put("HA_MASTER_SETTINGS", this.getMasterSettings(request, productName));
         HADetails.put("SERVER_CONTEXT_PATH", HAHandler.getContextPathValue(request));
         HADetails.put("NO_ESSENTIAL_ADDON_EXEMPTION", !Boolean.valueOf(ADSSPPersUtil.getSyMParameter("EA_ADDON_RESTRICT_EXEMPTED")));
         CommonUtil.setResponseJSON(response, HADetails.toString());
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in HAAction.getHADetails() -> " + var5);
      }
   }

   private JSONObject getMasterSettings(HttpServletRequest request, String productName) throws Exception {
      JSONObject productDetails = JumpToHandler.getProductSettings(productName, request, false, false);
      Iterator it = productDetails.keys();
      String key = null;

      while (it.hasNext()) {
         key = (String)it.next();
      }

      JSONObject masterSettings = productDetails.getJSONObject(key);
      if (productName.equalsIgnoreCase(CommonUtil.getProductName())) {
         masterSettings.put("PROTOCOL", request.getScheme());
         masterSettings.put("HOST", request.getServerName());
         masterSettings.put("PORT", request.getServerPort());
      }

      String masterHost = (String)masterSettings.get("HOST");
      if (masterHost.equalsIgnoreCase("localhost") || masterHost.equalsIgnoreCase("127.0.0.1")) {
         masterHost = InetAddress.getLocalHost().getHostName();
      }

      masterSettings.put("HOST", masterHost);
      return masterSettings;
   }

   public void save(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String productName = request.getParameter("HA_PRODUCT");
      if (productName == null) {
         productName = CommonUtil.getProductName();
      }

      HAClusterHandler.setHACredential(request.getParameter("SLAVE_ADMIN_NAME"), request.getParameter("SLAVE_ADMIN_PASSWORD"), productName);
      JSONObject settings = null;
      JSONObject masterSettings = this.getMasterSettings(request, productName);

      try {
         String status = request.getParameter("STATUS");
         if ("true".equalsIgnoreCase(status)) {
            settings = new JSONObject();
            settings.put("MASTER_SERVER_NAME", (String)masterSettings.get("HOST"));
            settings.put("SLAVE_SERVER_NAME", request.getParameter("SLAVE_SERVER_NAME"));
            settings.put("SLAVE_ADMIN_NAME", request.getParameter("SLAVE_ADMIN_NAME"));
            settings.put("SLAVE_ADMIN_PASSWORD", request.getParameter("SLAVE_ADMIN_PASSWORD"));
            settings.put("MASTER_ADMIN_NAME", request.getParameter("SLAVE_ADMIN_NAME"));
            settings.put("MASTER_ADMIN_PASSWORD", request.getParameter("SLAVE_ADMIN_PASSWORD"));
            settings.put("PUBLIC_IP", request.getParameter("PUBLIC_IP"));
            if (request.getParameter("VIRTUAL_HOST_NAME") != null) {
               settings.put("VIRTUAL_HOST_NAME", request.getParameter("VIRTUAL_HOST_NAME"));
            }
         } else {
            settings = HAHandler.getSettings(productName);
         }

         settings.put("MASTER_SERVER_PORT", (Integer)masterSettings.get("PORT"));
         settings.put("MASTER_SERVER_PROTOCOL", (String)masterSettings.get("PROTOCOL"));
         settings.put("SLAVE_SERVER_PORT", (Integer)masterSettings.get("PORT"));
         settings.put("SLAVE_SERVER_PROTOCOL", (String)masterSettings.get("PROTOCOL"));
         settings.put("SERVER_CONTEXT_PATH", HAHandler.getContextPathValue(request));
         settings.put("STATUS", status);
         settings.put("HA_PRODUCT", productName);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAAction.save() -> " + var7);
      }

      JSONObject statusMsg = HAHandler.saveSettings(settings);
      response.setContentType("text/plain");
      response.getWriter().write(statusMsg.toString());
   }

   public void updateServiceCredentials(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject settings = this.getSettings(request);
         CommonUtil.setResponseJSON(response, HAHandler.updateServiceCredentials(settings).toString());
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAAction.installService() - > " + var4.getMessage());
      }
   }

   private JSONObject getSettings(HttpServletRequest request) {
      JSONObject settings = new JSONObject();

      try {
         String productName = request.getParameter("HA_PRODUCT");
         if (productName == null) {
            productName = CommonUtil.getProductName();
         }

         JSONObject masterSettings = this.getMasterSettings(request, productName);
         settings.put("HA_PRODUCT", productName);
         settings.put("MASTER_SERVER_NAME", (String)masterSettings.get("HOST"));
         settings.put("SLAVE_SERVER_NAME", request.getParameter("SLAVE_SERVER_NAME"));
         settings.put("MASTER_SERVER_PORT", (Integer)masterSettings.get("PORT"));
         settings.put("MASTER_SERVER_PROTOCOL", (String)masterSettings.get("PROTOCOL"));
         settings.put("SLAVE_SERVER_PORT", (Integer)masterSettings.get("PORT"));
         settings.put("SLAVE_SERVER_PROTOCOL", (String)masterSettings.get("PROTOCOL"));
         settings.put("USER_NAME", request.getParameter("ACCOUNT_NAME"));
         settings.put("DOMAIN_NAME", request.getParameter("DOMAIN"));
         settings.put("PASSWORD", request.getParameter("PASSWORD"));
         settings.put("SERVER_TYPE", request.getParameter("SERVER_TYPE"));
         settings.put("SERVER_CONTEXT_PATH", HAHandler.getContextPathValue(request));
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in HAAction.getsettings() - > " + var5.getMessage());
      }

      return settings;
   }

   public void restartServer(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         String productName = request.getParameter("HA_PRODUCT");
         JSONObject settings = HAHandler.getSettings(productName);
         settings.put("RESTART_MASTER", true);
         JSONObject masterSettings = this.getMasterSettings(request, productName);
         settings.put("MASTER_SERVER_PORT", (Integer)masterSettings.get("PORT"));
         settings.put("MASTER_SERVER_PROTOCOL", (String)masterSettings.get("PROTOCOL"));
         settings.put("SERVER_CONTEXT_PATH", HAHandler.getContextPathValue(request));
         HAClusterHandler.restartServer(settings);
         status.put("status", "success");
         CommonUtil.setResponseJSON(response, status.toString());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAAction.restart() -> " + var7);
         status.put("status", "error");
         CommonUtil.setResponseJSON(response, status.toString());
      }
   }

   public void installService(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject settings = this.getSettings(request);
         CommonUtil.setResponseJSON(response, HAHandler.installService(settings).toString());
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAAction.installService() - > " + var4.getMessage());
      }
   }
}
