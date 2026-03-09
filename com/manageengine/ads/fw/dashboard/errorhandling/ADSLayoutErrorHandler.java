package com.manageengine.ads.fw.dashboard.errorhandling;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.LayoutUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.i18n.I18N;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSLayoutErrorHandler {
   private static final Logger LOGGER = Logger.getLogger(ADSLayoutErrorHandler.class.getName());
   private static HashMap<String, String> errorCodeVsHandlerMethod;
   private static volatile ADSLayoutErrorHandler instance = null;
   private static final String FW_DASHBOARD_ERROR_HANDLER_IMPL_CLASS = "FW_DASHBOARD_ERROR_HANDLER_IMPL_CLASS";
   public static ADSLayoutErrorHandler errorHandlingAdapter;

   public static ADSLayoutErrorHandler getInstance() {
      if (instance == null) {
         synchronized (ADSLayoutErrorHandler.class) {
            if (instance == null) {
               if (errorHandlingAdapter != null) {
                  instance = errorHandlingAdapter;
               } else {
                  instance = new ADSLayoutErrorHandler();
               }
            }
         }
      }

      return instance;
   }

   protected ADSLayoutErrorHandler() {
   }

   public static void loadADSLayoutErrorCache() {
      try {
         errorCodeVsHandlerMethod = new HashMap<>();
         Iterator<Row> adsErrorCodeRows = CommonUtil.getCachedPersistence().get("ADSLayoutErrorDetails", (Criteria)null).getRows("ADSLayoutErrorDetails");

         while (adsErrorCodeRows.hasNext()) {
            Row adsErrorCodeRow = adsErrorCodeRows.next();
            String errorCode = (String)adsErrorCodeRow.get("ERROR_CODE");
            String errorHandlerMethod = (String)adsErrorCodeRow.get("ERROR_HANDLER_METHOD");
            errorCodeVsHandlerMethod.put(errorCode, errorHandlerMethod);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while loading error cache ", (Throwable)var4);
      }
   }

   public JSONObject getErrorComponent(JSONObject errorParams) {
      JSONObject errorResponse = new JSONObject();

      try {
         String errorCode = errorParams.optString("ERROR_CODE");
         String methodName = errorCodeVsHandlerMethod.get(errorCode);
         if (methodName != null) {
            errorResponse = (JSONObject)errorHandlingAdapter.getClass().getMethod(methodName, JSONObject.class).invoke(this, errorParams);
         } else {
            errorResponse = this.unableToLoadComponent(errorParams);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var5);
      }

      return errorResponse;
   }

   public JSONObject userNotFoundErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         ADSResourceBundle resourceBundle = (ADSResourceBundle)errorParams.opt("RESOURCE_BUNDLE");
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         String subMessage = resourceBundle.handleGetObject("ads.dashboard.accountnotconfigured.errorhandler.text2", new String[]{productDisplayName});
         errorComponent.put("MESSAGE", I18N.getInstance().getBundle().getString("ads.dashboard.accountnotconfigured.errorhandler.text1"));
         errorComponent.put("SUB_MESSAGE", subMessage);
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var7);
      }

      return errorComponent;
   }

   public JSONObject unableToLoadComponent(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         errorComponent.put("MESSAGE", I18N.getInstance().getBundle().getString("ads.home.layout.dashboard.component_unavailable"));
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var5);
      }

      return errorComponent;
   }

   public JSONObject incompatibleWidgetErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         ADSResourceBundle resourceBundle = (ADSResourceBundle)errorParams.opt("RESOURCE_BUNDLE");
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         errorComponent.put("MESSAGE", resourceBundle.getString("ads.dashboard.widget.incompatible_product_version"));
         errorComponent.put("SUB_MESSAGE", resourceBundle.handleGetObject("ads.dashboard.widget.incomp.sub_message", new String[]{productDisplayName}));
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("ADD_INCOMPATIBLE_TAB_TO_DASHBOARD", true);
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var6);
      }

      return errorComponent;
   }

   public JSONObject productDisintegrationErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         ADSResourceBundle resourceBundle = (ADSResourceBundle)errorParams.opt("RESOURCE_BUNDLE");
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         String subMessage = resourceBundle.handleGetObject("ads.dashboard.componentnotintegrated.errormessage.text", new String[]{productDisplayName});
         errorComponent.put("MESSAGE", I18N.getInstance().getBundle().getString("ads.home.employee_search.component_notintegrated"));
         errorComponent.put("SUB_MESSAGE", subMessage);
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("LINK_TITLE", I18N.getInstance().getBundle().getString("ads.admin.integration_settings.button.integrate_now"));
         errorComponent.put("ACTION", "INTEGRATE_NOW");
         errorComponent.put("LINK", I18N.getInstance().getBundle().getString("ads.dashboard.integratenow.url") + productDisplayName);
         errorComponent.put("DELETE_WIDGETS", true);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var7);
      }

      return errorComponent;
   }

   public JSONObject componentDownErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         ADSResourceBundle resourceBundle = (ADSResourceBundle)errorParams.opt("RESOURCE_BUNDLE");
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         String message = resourceBundle.getString("ads.admin.reverseproxy.component_down");
         String subMessage = resourceBundle.handleGetObject("ads.dashboard.componentdown.errorhandler.text1", new String[]{productDisplayName});
         errorComponent.put("MESSAGE", message);
         errorComponent.put("SUB_MESSAGE", subMessage);
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("LINK", resourceBundle.getString("ads.dashboard.troubleshooting.url"));
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("LINK_TITLE", resourceBundle.getString("ads.dashboard.troubleshoot.errormessage.text"));
         errorComponent.put("ACTION", "TROUBLESHOOT_NOW");
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var8);
      }

      return errorComponent;
   }

   public JSONObject productInactivationErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         ADSResourceBundle resourceBundle = (ADSResourceBundle)errorParams.opt("RESOURCE_BUNDLE");
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         String message = resourceBundle.getString("ads.dashboard.product.inactivation.text");
         String subMessage = resourceBundle.handleGetObject("ads.dashboard.product.inactivation.text1", new String[]{productDisplayName});
         errorComponent.put("MESSAGE", message);
         errorComponent.put("SUB_MESSAGE", subMessage);
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("LINK", "/Promotion.do?pName=" + productDisplayName);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("LINK_TITLE", resourceBundle.getString("ads.dashboard.activate.errormessage.text"));
         errorComponent.put("ACTION", "TROUBLESHOOT_NOW");
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var8);
      }

      return errorComponent;
   }

   public JSONObject apiNotFoundErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         errorComponent.put("MESSAGE", I18N.getInstance().getBundle().getString("ads.dashboard.error.api_not_found"));
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var5);
      }

      return errorComponent;
   }

   public JSONObject pointProductWidgetDeletionHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         errorComponent.put("MESSAGE", I18N.getInstance().getBundle().handleGetObject("ads.dashboard.widget_deleted", new String[]{productDisplayName}));
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var5);
      }

      return errorComponent;
   }

   public JSONObject connectionErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         errorComponent.put("MESSAGE", I18N.getInstance().getBundle().getString("ads.dashboard.widget.connection_error"));
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var5);
      }

      return errorComponent;
   }

   public JSONObject apiNotAuthErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         errorComponent.put("MESSAGE", I18N.getInstance().getBundle().getString("ads.restapi.error.api_not_authorized"));
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var5);
      }

      return errorComponent;
   }

   public JSONObject userDisabledErrorHandler(JSONObject errorParams) {
      JSONObject errorComponent = new JSONObject();

      try {
         Long productId = errorParams.optLong("PRODUCT_ID");
         String productDisplayName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
         errorComponent.put("MESSAGE", I18N.getInstance().getBundle().getString("ads.restapi.error.user_is_disabled"));
         errorComponent.put("POINT_PRODUCT_ID", productId);
         errorComponent.put("PRODUCT_DISPLAY_NAME", productDisplayName);
         errorComponent.put("DELETE_WIDGETS", false);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while processing error component ", (Throwable)var5);
      }

      return errorComponent;
   }

   static {
      loadADSLayoutErrorCache();
      ADSLayoutErrorHandler dashboardErrorHandlingAdapter = null;

      try {
         dashboardErrorHandlingAdapter = (ADSLayoutErrorHandler)ObjectFactory.getInstance().getInstance("FW_DASHBOARD_ERROR_HANDLER_IMPL_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in creating dashboard error handler instance ", (Throwable)var5);
      } finally {
         errorHandlingAdapter = dashboardErrorHandlingAdapter;
      }
   }
}
