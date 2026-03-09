package com.manageengine.ads.fw.sso.ntlm;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.text.MessageFormat;
import java.util.Iterator;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class NTLMSSOAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile NTLMSSOAPI instance = null;

   public static NTLMSSOAPI getInstance() {
      if (instance == null) {
         synchronized (NTLMSSOAPI.class) {
            if (instance == null) {
               instance = new NTLMSSOAPI();
            }
         }
      }

      return instance;
   }

   private NTLMSSOAPI() {
   }

   public String saveSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      String status = "success";
      response.setContentType("text/html");
      JSONObject result = new JSONObject();

      try {
         if (CommonUtil.isFIPSModeEnabled()) {
            result.put(
               "eSTATUS",
               MessageFormat.format(rb.getString("ads.admin.logon_settings.single_sign_on.fips_enabled_warning_msg"), CommonUtil.getProductDisplayName())
            );
            CommonUtil.setResponseJSON(response, result);
            return null;
         }

         if (!NTLMSSOUtil.isNTLMJarPresent()) {
            result.put("eSTATUS", rb.getString("ads.admin.ntlm_settings.jespajar.undefined"));
            CommonUtil.setResponseJSON(response, result);
            return null;
         }

         JSONObject params = JSONUtil.convertRequestToJSON(request);
         String domainName = request.getParameter("domainName");
         status = NTLMSSOSettings.setSSOProperties(request, domainName, false);
         if (status != null && !status.equals("success")) {
            status = rb.getString(status);
         }

         if (status.equalsIgnoreCase("success")) {
            JSONArray configureProducts = new JSONArray(params.optString("CONFIGURED_PRODUCTS", new JSONArray().toString()));
            JSONObject products = JSONUtil.convertToJSONObject(configureProducts);
            result = NTLMSSOSettings.syncSSOSettings(products);
            if (result.has("SAVE_SETTINGS_FAILED")) {
               status = "failed";
            }
         }
      } catch (Exception var10) {
         status = rb.getString("ads.admin.product_settings.general.sso.ntlm_computer_creation_error");
         var10.printStackTrace();
      }

      result.put("STATUS", status);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String enableSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      String status = "success";
      response.setContentType("text/html");
      JSONObject result = new JSONObject();

      try {
         if (CommonUtil.isFIPSModeEnabled()) {
            result.put(
               "eSTATUS",
               MessageFormat.format(rb.getString("ads.admin.logon_settings.single_sign_on.fips_enabled_warning_msg"), CommonUtil.getProductDisplayName())
            );
            CommonUtil.setResponseJSON(response, result);
            return null;
         }

         if (!NTLMSSOUtil.isNTLMJarPresent()) {
            result.put("eSTATUS", rb.getString("ads.admin.ntlm_settings.jespajar.undefined"));
            CommonUtil.setResponseJSON(response, result);
            return null;
         }

         JSONObject params = JSONUtil.convertRequestToJSON(request);
         String domainName = request.getParameter("DOMAIN_NAME");
         boolean autoCreate = false;
         if (request.getParameter("computerAccount") == null) {
            autoCreate = true;
         }

         status = NTLMSSOSettings.setSSOProperties(request, domainName, autoCreate);
         if (status != null && !status.equals("success")) {
            status = rb.getString(status);
         }

         if (status.equalsIgnoreCase("success")) {
            JSONArray configureProducts = new JSONArray(params.optString("CONFIGURED_PRODUCTS", new JSONArray().toString()));
            JSONObject products = JSONUtil.convertToJSONObject(configureProducts);
            result = NTLMSSOSettings.syncSSOSettings(products);
            if (result.has("SAVE_SETTINGS_FAILED")) {
               status = "failed";
            }
         }
      } catch (Exception var11) {
         status = rb.getString("ads.admin.product_settings.general.sso.ntlm_enable_error");
         var11.printStackTrace();
      }

      result.put("STATUS", status);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String disableSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      String status = "success";
      response.setContentType("text/html");
      JSONObject result = new JSONObject();

      try {
         JSONObject data = JSONUtil.convertRequestToJSON(request);
         JSONArray configureProducts = new JSONArray(data.optString("CONFIGURED_PRODUCTS", new JSONArray().toString()));
         JSONObject products = JSONUtil.convertToJSONObject(configureProducts);
         boolean isSAMLEnabled = data.optBoolean("IS_SAML_ENABLED", false);
         Iterator it = products.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject details = products.getJSONObject(key);
            if (isSAMLEnabled) {
               if (details.has("SAME_PRODUCT")) {
                  details.put("IS_ENABLED", false);
                  products = new JSONObject();
                  products.put(key, details);
                  break;
               }
            } else {
               details.put("IS_ENABLED", false);
            }

            products.put(key, details);
         }

         result = NTLMSSOSettings.syncSSOSettings(products);
         if (result.has("SAVE_SETTINGS_FAILED")) {
            status = "failed";
         }
      } catch (Exception var13) {
         status = rb.getString("ads.admin.product_settings.general.sso.ntlm_disable_error");
         var13.printStackTrace();
      }

      result.put("STATUS", status);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String getSSOInputs(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject ssoSettings = new JSONObject(NTLMSSOSettings.getSSOProperties(request.getParameter("DOMAIN_NAME")));
         CommonUtil.setResponseText(response, ssoSettings.toString());
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return null;
   }

   public String getSSOSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject ssoSettings = new JSONObject();
         Long loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
         JSONArray domainList = NTLMSSOSettings.getDomainList(loginId);
         ssoSettings.put("DOMAIN_LIST", domainList);
         ssoSettings.put("SSO_SETTINGS", NTLMSSOSettings.getSSOSettings(domainList));
         ssoSettings.put("PRODUCTS_DETAILS", NTLMSSOUtil.getNTLMConfiguredProducts());
         ssoSettings.put("IS_ENABLED", NTLMSSOUtil.getSSOStatus());
         ssoSettings.put("IS_JESPA_PRESENT", NTLMSSOUtil.isNTLMJarPresent());
         CommonUtil.setResponseText(response, "application/json", ssoSettings.toString());
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return null;
   }

   public String ssoConfiguration(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject result = new JSONObject();

      try {
         if (CommonUtil.isFIPSModeEnabled()) {
            result.put(
               "eSTATUS",
               MessageFormat.format(rb.getString("ads.admin.logon_settings.single_sign_on.fips_enabled_warning_msg"), CommonUtil.getProductDisplayName())
            );
            CommonUtil.setResponseJSON(response, result);
            return null;
         }

         if (!NTLMSSOUtil.isNTLMJarPresent()) {
            result.put("eSTATUS", rb.getString("ads.admin.ntlm_settings.jespajar.undefined"));
            CommonUtil.setResponseJSON(response, result);
            return null;
         }

         JSONObject data = JSONUtil.convertRequestToJSON(request);
         JSONArray domainConfig = new JSONArray(data.optString("DOMAIN_SSO_CONFIG", new JSONArray().toString()));
         JSONObject config = JSONUtil.convertToJSONObject(domainConfig);
         Iterator it = config.keys();
         JSONArray domainSSOCOnfig = new JSONArray();

         while (it.hasNext()) {
            String key = (String)it.next();
            domainSSOCOnfig.put(config.get(key));
         }

         NTLMSSOSettings settings = new NTLMSSOSettings();

         try {
            JSONObject ssoConfig = settings.setSSOConfiguration(domainSSOCOnfig);
            result.put("NTLM_SSO_CONFIGURATION", ssoConfig);
         } catch (Exception var17) {
            var17.printStackTrace();
         }

         boolean atleastOneSuccess = false;
         boolean allSuccess = true;
         JSONObject ntlmSSOConfiguration = result.getJSONObject("NTLM_SSO_CONFIGURATION");
         it = ntlmSSOConfiguration.keys();

         while (it.hasNext()) {
            String domainName = (String)it.next();
            JSONObject status = ntlmSSOConfiguration.getJSONObject(domainName);
            if (!atleastOneSuccess) {
               atleastOneSuccess = status.optString(domainName).equalsIgnoreCase("success");
            }

            if (allSuccess) {
               allSuccess = status.optString(domainName).equalsIgnoreCase("success");
            }
         }

         if (atleastOneSuccess) {
            JSONArray configureProducts = new JSONArray(data.optString("CONFIGURED_PRODUCTS", new JSONArray().toString()));
            JSONObject products = JSONUtil.convertToJSONObject(configureProducts);
            JSONObject configResult = NTLMSSOSettings.syncSSOSettings(products);
            if (configResult.has("SYNC_STATUS")) {
               result.put("SYNC_STATUS", configResult.get("SYNC_STATUS"));
            }

            if (configResult.has("SAVE_SETTINGS_FAILED")) {
               result.put("SAVE_SETTINGS", false);
            } else {
               result.put("SAVE_SETTINGS", true);
            }

            if (!allSuccess) {
               result.put("SAVE_PARTIALLY", true);
            }
         } else {
            result.put("SAVE_SETTINGS", false);
         }
      } catch (Exception var18) {
         result.put("SAVE_SETTINGS", false);
         var18.printStackTrace();
      }

      CommonUtil.setResponseText(response, "application/json", result.toString());
      return null;
   }
}
