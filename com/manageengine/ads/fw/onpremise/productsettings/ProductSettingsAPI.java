package com.manageengine.ads.fw.onpremise.productsettings;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.backup.ADSBackupPasswordProvider;
import com.manageengine.ads.fw.sso.cookie.SSOutHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ProductSettingsAPI {
   private Logger logger = Logger.getLogger("ADSLogger");
   private static volatile ProductSettingsAPI instance = null;

   private ProductSettingsAPI() {
   }

   public static ProductSettingsAPI getInstance() {
      if (instance == null) {
         synchronized (ProductSettingsAPI.class) {
            if (instance == null) {
               instance = new ProductSettingsAPI();
            }
         }
      }

      return instance;
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      String isSingleConsoleEnabled = null;

      try {
         JSONObject productSettings = ProductHandler.getSettings(request);
         request.setAttribute("PRODUCT_SETTINGS", productSettings);
         productSettings.put("ENABLE_SINGLE_SIGNOUT", String.valueOf(SSOutHandler.isSSOutEnabled()));
         isSingleConsoleEnabled = "true".equalsIgnoreCase(CommonUtil.getCentralizedSettings("SINGLE_CONSOLE")) ? "true" : "false";
         productSettings.put("ENABLE_SINGLE_CONSOLE", isSingleConsoleEnabled);
         this.logger.log(Level.INFO, "Product settings fetched from XML and DB successfully");
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return "productSettings";
   }

   public String update(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject result = ProductHandler.updateSettings(request);
         String status = result.optString("STATUS", null);
         if (status.equalsIgnoreCase("ads.admin.product_settings.successful_updated")) {
            request.setAttribute("sSTATUS", rb.getString(status));
         } else if (status.equalsIgnoreCase("ads.admin.product_settings.connection.select_protocol.http_used")) {
            request.setAttribute("eSTATUS", rb.getString(status));
         } else if (status.equalsIgnoreCase("ads.admin.product_settings.single_sign_out_and_single_console_not_updated")) {
            request.setAttribute("eSTATUS", rb.getString(status));
         } else if (status.equalsIgnoreCase("ads.admin.product_settings.single_sign_out_not_updated")) {
            request.setAttribute("eSTATUS", rb.getString(status));
         } else if (status.equalsIgnoreCase("ads.admin.product_settings.single_console_not_updated")) {
            request.setAttribute("eSTATUS", rb.getString(status));
         } else {
            request.setAttribute("eSTATUS", rb.getString(status));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return this.unspecified(request, response);
   }

   public String getProductSettings(HttpServletRequest request, HttpServletResponse response) {
      String isSingleConsoleEnabled = null;
      String isCustomSSOEnabled = null;
      boolean showSingleSignOn = false;

      try {
         JSONObject productSettings = ProductHandler.getSettings(request);
         productSettings.put("ENABLE_SINGLE_SIGNOUT", String.valueOf(SSOutHandler.isSSOutEnabled()));
         isSingleConsoleEnabled = "true".equalsIgnoreCase(CommonUtil.getCentralizedSettings("SINGLE_CONSOLE")) ? "true" : "false";
         productSettings.put("ENABLE_SINGLE_CONSOLE", isSingleConsoleEnabled);
         isCustomSSOEnabled = "true".equalsIgnoreCase(CommonUtil.getCentralizedSettings("CUSTOM_SSO")) ? "true" : "false";
         productSettings.put("ENABLE_SINGLE_SIGNON", isCustomSSOEnabled);
         showSingleSignOn = CommonUtil.getProductParamValue("SHOW_SINGLE_SIGNON") != null
            && CommonUtil.getProductParamValue("SHOW_SINGLE_SIGNON").equalsIgnoreCase("true");
         productSettings.put("SHOW_SINGLE_SIGNON", showSingleSignOn);
         CommonUtil.setResponseText(response, productSettings.toString());
         this.logger.log(Level.INFO, "Product settings fetched from XML and DB successfully");
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return null;
   }

   public String updateSettings(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseStatus = new JSONObject();

      try {
         JSONObject result = ProductHandler.updateSettings(request);
         String status = result.optString("STATUS", null);
         JSONArray syncResult = result.has("SYNC_STATUS") ? result.getJSONArray("SYNC_STATUS") : new JSONArray();
         if (syncResult.length() > 0) {
            responseStatus.put("SYNC_STATUS", syncResult);
         }

         if (status.equalsIgnoreCase("ads.admin.product_settings.successful_updated")) {
            responseStatus.put("sSTATUS", status);
         } else if (status.equalsIgnoreCase("ads.admin.product_settings.single_sign_out_and_single_console_sync_failure")) {
            responseStatus.put("wSTATUS", status);
         } else if (status.equalsIgnoreCase("ads.admin.product_settings.single_sign_out_sync_failure")) {
            responseStatus.put("wSTATUS", status);
         } else if (status.equalsIgnoreCase("ads.admin.product_settings.single_console_sync_failure")) {
            responseStatus.put("wSTATUS", status);
         } else if (status.equals("ads.admin.product_settings.connection.incorrect_keystore_password")) {
            responseStatus.put("eSTATUS", status);
         } else {
            responseStatus.put("eSTATUS", status);
         }
      } catch (Exception var7) {
         responseStatus.put("eSTATUS", "Failed to save the settings");
         var7.printStackTrace();
      }

      CommonUtil.setResponseText(response, responseStatus.toString());
      return null;
   }

   public String getPrivacySettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject jsonResponse = new JSONObject();

      try {
         String defaultPassword = ADSBackupPasswordProvider.getDefaultPassword();
         String currentPassword = ADSBackupPasswordProvider.getPassword();
         boolean isBackupPwdChanged = false;
         if (!defaultPassword.equals(currentPassword)) {
            isBackupPwdChanged = true;
         }

         jsonResponse.put("IS_DB_BACKUP_PASSWORD_CHANGED", isBackupPwdChanged);
      } catch (Exception var7) {
         this.logger.log(Level.INFO, "", (Throwable)var7);
      }

      CommonUtil.setResponseJSON(response, jsonResponse);
      return null;
   }

   public String updatePrivacySettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject jsonResponse = new JSONObject();

      try {
         boolean useDefaultBackupPwd = Boolean.parseBoolean(request.getParameter("USE_DEFAULT_DB_BACKUP_PWD"));
         if (useDefaultBackupPwd) {
            ADSBackupPasswordProvider.setPassword(ADSBackupPasswordProvider.getDefaultPassword());
            jsonResponse.put("sSTATUS", "ads.admin.privacy_settings.success");
         } else {
            String password = request.getParameter("DB_BACKUP_PASSWORD");
            if (password != null && password.length() >= 8) {
               ADSBackupPasswordProvider.setPassword(password);
               jsonResponse.put("sSTATUS", "ads.admin.privacy_settings.success");
            } else {
               jsonResponse.put("eSTATUS", "ads.admin.privacy_settings.invalid_db_bkp_password");
            }
         }
      } catch (Exception var6) {
         this.logger.log(Level.INFO, "", (Throwable)var6);
         jsonResponse.put("eSTATUS", "ads.admin.privacy_settings.error");
      }

      CommonUtil.setResponseJSON(response, jsonResponse);
      return null;
   }
}
