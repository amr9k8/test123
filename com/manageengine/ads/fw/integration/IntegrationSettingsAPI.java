package com.manageengine.ads.fw.integration;

import com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IntegrationSettingsAPI implements IntegrationConstants {
   public static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile IntegrationSettingsAPI instance = null;

   public static IntegrationSettingsAPI getInstance() {
      if (instance == null) {
         synchronized (IntegrationSettingsAPI.class) {
            if (instance == null) {
               instance = new IntegrationSettingsAPI();
            }
         }
      }

      return instance;
   }

   public String save(HttpServletRequest request, HttpServletResponse response) {
      JSONObject productSettings = new JSONObject();

      JSONObject statusObj;
      try {
         productSettings = this.processProductSettingsParams(request);
         statusObj = IntegrationHandler.save(productSettings);
      } catch (Exception var6) {
         statusObj = this.handleIntegrationFailure(var6, productSettings);
      }

      CommonUtil.setResponseJSON(response, statusObj);
      return null;
   }

   public String remove(HttpServletRequest request, HttpServletResponse response) {
      JSONObject productSettings = new JSONObject();

      JSONObject statusObj;
      try {
         productSettings = this.processProductSettingsParams(request);
         statusObj = IntegrationHandler.remove(productSettings);
      } catch (Exception var6) {
         statusObj = this.handleIntegrationFailure(var6, productSettings);
      }

      CommonUtil.setResponseJSON(response, statusObj);
      return null;
   }

   public String enableDisable(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject statusObj = new JSONObject();

      try {
         Long productId = Long.parseLong(request.getParameter("PRODUCT_ID"));
         boolean isEnabled = "true".equalsIgnoreCase(request.getParameter("IS_ENABLED"));
         statusObj = IntegrationHandler.enableDisable(productId, isEnabled);
      } catch (Exception var6) {
         statusObj.put("eSTATUS", var6.getMessage());
      }

      CommonUtil.setResponseJSON(response, statusObj);
      return null;
   }

   public String synchronizeNow(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONArray synchronizedProducts = IntegrationHandler.synchronize(rb);
         CommonUtil.setResponseJSON(response, synchronizedProducts.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occurred in Integration synchronizeNow()", (Throwable)var5);
      }

      return null;
   }

   public String getIntegrationSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONArray integrationSettings = new JSONArray();

      try {
         integrationSettings = IntegrationHandler.getIntegrationSettings();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception occured in getIntegrationSettings()", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, integrationSettings.toString());
      return null;
   }

   public String getIntegratedProducts(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject integratedProducts = IntegrationHandler.getIntegratedProducts(JumpToHandler.getProductSettingsWOP(request, false), rb);
         CommonUtil.setResponseJSON(response, integratedProducts);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occurred in Integration getIntegratedProducts().", (Throwable)var5);
      }

      return null;
   }

   public String getIntegratedProductsStatus(HttpServletRequest request, HttpServletResponse response) {
      JSONObject integratedProducts = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         integratedProducts = IntegrationHandler.getIntegratedProductStatus(JumpToHandler.getProductSettingsWOP(request, false), rb);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occurred in Integration getIntegratedProductStatus().", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, integratedProducts);
      return null;
   }

   public void saveCustomProduct(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
         JSONObject fileJson = requestParams.has("REQUEST_ITEMS")
            ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "logoimage")
            : FileUtil.getFileFromRequest(request, "logoimage");
         JSONObject statusObj = IntegrationHandler.saveCustomProduct(requestParams.getJSONObject("REQUEST_PARAMS"), fileJson);
         CommonUtil.setResponseJSON(response, statusObj);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occurred in Integration saveCustomProducts().", (Throwable)var6);
      }
   }

   public JSONObject processProductSettingsParams(HttpServletRequest request) throws Exception {
      JSONObject productSettings = new JSONObject();
      int port = Integer.parseInt(request.getParameter("PORT"));
      String updateType = request.getParameter("UPDATE_TYPE");
      String username = request.getParameter("USERNAME");
      String password = request.getParameter("PASSWORD");
      Long productId = StringUtil.isNullOrEmpty(request.getParameter("PRODUCT_ID")) ? null : Long.parseLong(request.getParameter("PRODUCT_ID"));
      productSettings.put("HOST", request.getParameter("HOST"));
      productSettings.put("PORT", port);
      productSettings.put("UPDATE_TYPE", updateType);
      productSettings.put("PROTOCOL", request.getParameter("PROTOCOL"));
      productSettings.put("CONTEXT", request.getParameter("CONTEXT"));
      productSettings.put("IS_ENABLED", request.getParameter("IS_ENABLED"));
      productSettings.put("USERNAME", username);
      productSettings.put("PASSWORD", password);
      productSettings.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
      productSettings.put("mTCall", request.getParameter("mTCall"));
      productSettings.put("REQUEST_SCHEME", request.getScheme());
      productSettings.put("REQUEST_SERVER_NAME", request.getServerName());
      productSettings.put("REQUEST_PORT", request.getServerPort());
      productSettings.put("REQUEST_CONTEXT", request.getContextPath());
      productSettings.put("PRODUCT_ID", productId);
      JSONObject parentProductSettings = new JSONObject();
      parentProductSettings.put("PARENT_PROTOCOL", request.getScheme());
      productSettings.put("PARENT_PRODUCT_DETAILS", parentProductSettings);
      return productSettings;
   }

   public JSONObject handleIntegrationFailure(Exception integrationException, JSONObject productSettings) {
      String errorStatus;
      try {
         JSONObject errorStatusObject = new JSONObject(integrationException.getMessage());
         if (errorStatusObject.optString("ERROR_CODE").equals("00001000")) {
            errorStatus = "ads.admin.integration_settings.message.super_admin_credential";
         } else {
            errorStatus = errorStatusObject.optString("STATUS_MESSAGE", null);
         }
      } catch (Exception var6) {
         Properties errorProperties = new RestAPIErrorHandlerImpl().getErrorProperties(var6.getMessage());
         errorStatus = errorProperties != null ? errorProperties.getProperty("STATUS_MESSAGE") : var6.getMessage();
      }

      JSONObject statusObj = new JSONObject();
      statusObj.put("eSTATUS", errorStatus);
      return statusObj;
   }

   public void setNotifierStatus(HttpServletRequest request, HttpServletResponse response) {
      String selectedStatus = request.getParameter("SELECTED_STATUS");
      if (selectedStatus.equals("DO_NOT_RECOMMEND")) {
         JSONArray availableProducts = IntegrationHandler.getDiscoveredProductDetails();

         for (int i = 0; i < availableProducts.length(); i++) {
            JSONObject currentProduct = availableProducts.getJSONObject(i);
            long productID = currentProduct.getLong("PRODUCT_ID");
            IntegrationHandler.setUserSpecificNotifierDetails(UserHandler.getUserId(), productID, false);
         }
      } else if (selectedStatus.equals("REMIND_LATER")) {
         HttpSession session = request.getSession();
         session.setAttribute("HIDE_LOCAL_INTEGRATION_NOTIFIER", true);
      }
   }

   public static String getAvailableProductDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();

      try {
         HttpSession session = request.getSession();
         boolean hideLocalIntegrationNotifier = session.getAttribute("HIDE_LOCAL_INTEGRATION_NOTIFIER") != null
            && (Boolean)session.getAttribute("HIDE_LOCAL_INTEGRATION_NOTIFIER");
         if (UserHandler.isAdmin() && !hideLocalIntegrationNotifier) {
            JSONArray availableProducts = IntegrationHandler.getDiscoveredProductDetails();
            result.put("AVAILABLE_PRODUCTS", availableProducts);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getAvailableProductDetails ", (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, result);
      return null;
   }
}
