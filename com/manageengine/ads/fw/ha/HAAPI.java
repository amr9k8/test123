package com.manageengine.ads.fw.ha;

import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.net.InetAddress;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class HAAPI {
   private Logger logger = Logger.getLogger("ADSLogger");
   private static volatile HAAPI instance = null;

   public static HAAPI getInstance() {
      if (instance == null) {
         synchronized (HAAPI.class) {
            if (instance == null) {
               instance = new HAAPI();
            }
         }
      }

      return instance;
   }

   private HAAPI() {
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      try {
         String productName = request.getParameter("HA_PRODUCT");
         if (productName == null) {
            productName = CommonUtil.getProductName();
         }

         JSONObject haSettings = HAHandler.getSettings(productName);
         request.setAttribute("HA_SETTINGS", haSettings);
         request.setAttribute("HA_PRODUCTS", HAHandler.getIntegratedProducts());
         request.setAttribute("HA_MASTER_SETTINGS", this.getMasterSettings(request, productName));
      } catch (Exception var5) {
         this.logger.log(Level.SEVERE, "Exception in HAAction.unspecified() -> " + var5);
      }

      return "haconfig";
   }

   public String testConnection(HttpServletRequest request, HttpServletResponse response) {
      String productName = request.getParameter("PRODUCT_NAME");
      String server = request.getParameter("SERVER");
      String serverStatus = JumpToHandler.testConnection(HAHandler.getServerURL(productName, server)) ? "success" : "failed";
      CommonUtil.setResponseText(response, serverStatus);
      return null;
   }

   public String restart(HttpServletRequest request, HttpServletResponse response) {
      try {
         String productName = request.getParameter("HA_PRODUCT");
         JSONObject settings = HAHandler.getSettings(productName);
         String userName = settings.optString("USERNAME");
         String password = settings.optString("PASSWORD");
         HAClusterHandler.setHACredential(userName, password, productName);
         settings.put("RESTART_MASTER", true);
         JSONObject masterSettings = this.getMasterSettings(request, productName);
         settings.put("MASTER_SERVER_PORT", (Integer)masterSettings.get("PORT"));
         settings.put("MASTER_SERVER_PROTOCOL", (String)masterSettings.get("PROTOCOL"));
         settings.put("SERVER_CONTEXT_PATH", HAHandler.getContextPathValue(request));
         HAClusterHandler.restartServer(settings);
         CommonUtil.setResponseText(response, "success");
      } catch (Exception var8) {
         this.logger.log(Level.SEVERE, "Exception in HAAction.restart() -> " + var8);
         CommonUtil.setResponseText(response, "error");
      }

      return null;
   }

   public String save(HttpServletRequest request, HttpServletResponse response) throws Exception {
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
         this.logger.log(Level.SEVERE, "Exception in HAAction.save() -> " + var7);
      }

      JSONObject statusMsg = HAHandler.saveSettings(settings);
      response.setContentType("text/plain");
      response.getWriter().write(statusMsg.toString());
      return null;
   }

   public String getHADetails(HttpServletRequest request, HttpServletResponse response) {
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
         CommonUtil.setResponseText(response, HADetails.toString());
      } catch (Exception var5) {
         this.logger.log(Level.SEVERE, "Exception in HAAction.getHADetails() -> " + var5);
      }

      return null;
   }

   public String getHASettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject haSettings = new JSONObject();
         JSONArray products = JSONUtil.concatJSONArray(
            new JSONArray().put(this.getMasterSettings(request, CommonUtil.getParentAppName())), HAHandler.getIntegratedProducts()
         );
         JSONObject featuredProducts = FeatureUtil.getFeatures("HIGH_AVAILABILITY");

         for (int i = 0; i < products.length(); i++) {
            JSONObject product = products.getJSONObject(i);
            String productName = product.optString("PRODUCT_NAME", null);
            String productID = product.optString("PRODUCT_ID", null);
            long productId = Long.parseLong(productID);
            new JSONObject();
            JSONObject licenseConfig = LicenseHandler.getModuleLicenseDetails(productId, "HIGH_AVAILABILITY");
            if (licenseConfig.optString("LIC_WAR_MSG").equalsIgnoreCase("ads.restapi.error.no_response")) {
               licenseConfig.put("IS_LICENSED", true);
            }

            product.put("LICENSE_DETAILS", licenseConfig);
            if (featuredProducts.has(productID) && featuredProducts.getJSONObject(productID).optBoolean("IS_ENABLED", true)) {
               product.put("IS_FEATURE_ENABLED", "true");
            } else {
               if (featuredProducts.has(productID) || !productName.equals("ManageEngine ADManager Plus")) {
                  continue;
               }

               product.put("IS_FEATURE_ENABLED", "true");
            }

            product.put("HA_SETTINGS", HAHandler.getHASettings(productName));
            product.put("HA_MASTER_SETTINGS", this.getMasterSettings(request, productName));
            product.put("SERVER_CONTEXT_PATH", HAHandler.getContextPathValue(request));
            haSettings.put(productID, product);
         }

         CommonUtil.setResponseText(response, haSettings.toString());
      } catch (Exception var13) {
         this.logger.log(Level.SEVERE, "Exception in HAAction.getHASettings() -> " + var13);
      }

      return null;
   }

   public String restartServer(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject status = new JSONObject();

      try {
         String productName = request.getParameter("HA_PRODUCT");
         JSONObject settings = HAHandler.getSettings(productName);
         String userName = settings.optString("USERNAME");
         String password = settings.optString("PASSWORD");
         HAClusterHandler.setHACredential(userName, password, productName);
         settings.put("RESTART_MASTER", true);
         JSONObject masterSettings = this.getMasterSettings(request, productName);
         settings.put("MASTER_SERVER_PORT", (Integer)masterSettings.get("PORT"));
         settings.put("MASTER_SERVER_PROTOCOL", (String)masterSettings.get("PROTOCOL"));
         settings.put("SERVER_CONTEXT_PATH", HAHandler.getContextPathValue(request));
         HAClusterHandler.restartServer(settings);
         status.put("status", "success");
         CommonUtil.setResponseText(response, status.toString());
      } catch (Exception var9) {
         this.logger.log(Level.SEVERE, "Exception in HAAction.restart() -> " + var9);
         status.put("status", "error");
         CommonUtil.setResponseText(response, status.toString());
      }

      return null;
   }

   public String installService(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject settings = this.getSettings(request);
         HAClusterHandler.setHACredential(
            request.getParameter("SLAVE_ADMIN_NAME"), request.getParameter("SLAVE_ADMIN_PASSWORD"), settings.optString("HA_PRODUCT", null)
         );
         CommonUtil.setResponseText(response, HAHandler.installService(settings).toString());
      } catch (Exception var4) {
         this.logger.log(Level.SEVERE, "Exception in HAAction.installService() - > " + var4.getMessage());
      }

      return null;
   }

   public String updateServiceCredentials(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject settings = this.getSettings(request);
         HAClusterHandler.setHACredential(
            request.getParameter("SLAVE_ADMIN_NAME"), request.getParameter("SLAVE_ADMIN_PASSWORD"), settings.optString("HA_PRODUCT", null)
         );
         CommonUtil.setResponseText(response, HAHandler.updateServiceCredentials(settings).toString());
      } catch (Exception var4) {
         this.logger.log(Level.SEVERE, "Exception in HAAction.installService() - > " + var4.getMessage());
      }

      return null;
   }

   public String updateCredentials(HttpServletRequest request, HttpServletResponse response) {
      try {
         String credentails = request.getParameter("CREDENTIALS");
         CommonUtil.setResponseText(response, HAHandler.updateCredentials(new JSONObject(credentails)).toString());
      } catch (Exception var4) {
         this.logger.log(Level.INFO, "Exception in HAAction.updateCredentials() - > " + var4.getMessage());
      }

      return null;
   }

   public String updateHAProductDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = new JSONObject();

      try {
         String haProduct = request.getParameter("HA_PRODUCT");
         String method = request.getParameter("ACTION");
         JSONObject clusterSettings = request.getParameter("CLUSTER_SETTINGS") != null
            ? new JSONObject(HAClusterUtil.decodeBase64Param(request.getParameter("CLUSTER_SETTINGS")))
            : null;
         status.put("STATUS", "error");
         if (method.equalsIgnoreCase("update")) {
            HAHandler.updateHASettings(clusterSettings);
            status.put("STATUS", "success");
         } else if (method.equalsIgnoreCase("remove")) {
            HAHandler.removeHASettings(clusterSettings.optString("HA_PRODUCT", null));
            status.put("STATUS", "success");
         } else if (method.equalsIgnoreCase("notifyParentProduct")) {
            status.put("CLUSTER_SETTINGS", HAClusterUtil.encodeBase64Param(HAHandler.getSettings(haProduct).toString()));
            status.put("STATUS", "success");
         } else if (method.equalsIgnoreCase("exists") && HAHandler.isHAEnabled()) {
            status.put("STATUS", "success");
         }
      } catch (Exception var7) {
         this.logger.log(Level.INFO, "Exception in Notify Parent Product() - > " + var7.getMessage());
      }

      CommonUtil.setResponseText(response, status.toString());
      return null;
   }

   public JSONObject getMasterSettings(HttpServletRequest request, String productName) throws Exception {
      JSONObject productDetails = JumpToHandler.getProductSettings(productName, request, false, false, false);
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
      if (masterHost.equalsIgnoreCase("localhost") || masterHost.equalsIgnoreCase(InetAddress.getLoopbackAddress().getHostAddress())) {
         masterHost = InetAddress.getLocalHost().getHostName();
      }

      masterSettings.put("HOST", masterHost);
      return masterSettings;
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
         this.logger.log(Level.SEVERE, "Exception in HAAction.getsettings() - > " + var5.getMessage());
      }

      return settings;
   }

   public String updateHostNameInChildProducts(HttpServletRequest request, HttpServletResponse response) {
      String res = "ERROR";

      try {
         JSONObject req = com.manageengine.ads.fw.common.util.JSONUtil.convertRequestToJSON(request);
         String productName = req.optString("PRODUCT_NAME", null);
         Long productId = CommonUtil.getProductId(productName);
         JSONObject prodDetails = JumpToHandler.getProductSettings(productName);
         prodDetails.getJSONObject(String.valueOf(prodDetails.keys().next())).put("HOST", req.optString("HOST", null));
         JumpToHandler.updateSettings(prodDetails.getJSONObject(String.valueOf(prodDetails.keys().next())));
         res = "SUCCESS";
      } catch (Exception var8) {
         this.logger.log(Level.INFO, "", (Throwable)var8);
      }

      CommonUtil.setResponseJSON(response, res);
      return null;
   }
}
