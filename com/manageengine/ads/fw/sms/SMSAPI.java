package com.manageengine.ads.fw.sms;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SMSAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile SMSAPI instance = null;

   private SMSAPI() {
   }

   public static SMSAPI getInstance() {
      if (instance == null) {
         synchronized (SMSAPI.class) {
            if (instance == null) {
               instance = new SMSAPI();
            }
         }
      }

      return instance;
   }

   public String getSMSSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      new JSONObject();

      try {
         JSONObject smsSettings = SMSHandler.getSMSSettings();
         JSONObject apiSettings = smsSettings.optJSONObject("API_SETTINGS");
         if (apiSettings != null) {
            String selectedProvider = smsSettings.optString("SELECTED_PROVIDER", null);
            if (selectedProvider.equalsIgnoreCase("Custom")) {
               JSONObject params = new JSONObject(apiSettings.optString("ACCESS_PARAM", new JSONObject().toString()));
               SMSHandler.removeCustomSMSParameterField(params);
               if (params.has("CUSTOM_SMPP_PASSWORD")) {
                  params.remove("CUSTOM_SMPP_PASSWORD");
               }

               if (params.has("CUSTOM_MAIL_PASSWORD")) {
                  params.remove("CUSTOM_MAIL_PASSWORD");
               }

               apiSettings.put("ACCESS_PARAM", params.toString());
            }

            smsSettings.put("API_SETTINGS", apiSettings);
         }

         CommonUtil.setResponseJSON(response, smsSettings.toString());
         if (apiSettings != null) {
            JSONObject auditDetails = new JSONObject();
            auditDetails.put("AUDIT_NAME", "GetSMSSettings");
            auditDetails.put("RESPONSE", apiSettings);
            SMSHandler.updateAuditDetails(request, auditDetails);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return null;
   }

   public String setSMSSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      JSONObject auditStatus = new JSONObject();

      try {
         JSONObject smsSettings = new JSONObject(request.getParameter("SMS_SETTINGS"));
         JSONObject apiSettings = smsSettings.getJSONObject("API_SETTINGS");
         String providerName = smsSettings.optString("SELECTED_PROVIDER", null);
         Long providerId = SMSHandler.getProviderId(providerName);
         if (apiSettings.has("ACCESS_PARAM")) {
            JSONObject accessparamObj = apiSettings.getJSONObject("ACCESS_PARAM");
            if (accessparamObj.has("CUSTOM_SMPP_PASSWORD")) {
               accessparamObj.put("CUSTOM_SMPP_PASSWORD", StrUtil.decryptString(accessparamObj.optString("CUSTOM_SMPP_PASSWORD", null)));
            }

            if (accessparamObj.has("CUSTOM_MAIL_PASSWORD")) {
               accessparamObj.put("CUSTOM_MAIL_PASSWORD", StrUtil.decryptString(accessparamObj.optString("CUSTOM_MAIL_PASSWORD", null)));
            }

            apiSettings.put("ACCESS_PARAM", accessparamObj.toString());
         } else {
            apiSettings.put("ACCESS_PARAM", apiSettings.get("ACCESS_PARAM_STRING").toString());
            apiSettings.remove("ACCESS_PARAM_STRING");
         }

         apiSettings.put("PROVIDER_ID", providerId);
         JSONObject smsAccount = new JSONObject();
         smsAccount.put("PROVIDER_ID", providerId);
         smsAccount.put("IS_SELECTED", Boolean.TRUE);
         smsAccount.put("NO_OF_SMS_SENT", "0");
         smsSettings.put("PROVIDER_ID", providerId);
         smsSettings.put("API_SETTINGS", apiSettings);
         smsSettings.put("SMS_ACCOUNT", smsAccount);
         SMSHandler.setSMSSettings(smsSettings);
         status.put("sSTATUS", "ads.admin.server_settings.sms_settings.success");
         auditStatus.put("sSTATUS", "ads.admin.server_settings.sms_settings.success");
      } catch (Exception var10) {
         status.put("eSTATUS", "ads.admin.server_settings.sms_settings.failed");
         auditStatus.put("eSTATUS", "ads.admin.server_settings.sms_settings.failed");
         auditStatus.put("ERROR_MESSAGE", var10.getMessage());
         logger.log(Level.INFO, "", (Throwable)var10);
      }

      CommonUtil.setResponseText(response, status.toString());
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SetSMSSettings");
      auditDetails.put("STATUS", auditStatus);
      SMSHandler.updateAuditDetails(request, auditDetails);
      return null;
   }

   public String sendTestSMS(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      JSONObject auditStatus = new JSONObject();

      try {
         JSONObject smsSettings = new JSONObject(request.getParameter("SMS_SETTINGS"));
         JSONObject apiSettings = smsSettings.getJSONObject("API_SETTINGS");
         String providerName = smsSettings.optString("SELECTED_PROVIDER", null);
         Long providerId = SMSHandler.getProviderId(providerName);
         if (apiSettings.has("ACCESS_PARAM")) {
            JSONObject accessparamObj = apiSettings.getJSONObject("ACCESS_PARAM");
            if (accessparamObj.has("CUSTOM_SMPP_PASSWORD")) {
               accessparamObj.put("CUSTOM_SMPP_PASSWORD", StrUtil.decryptString(accessparamObj.optString("CUSTOM_SMPP_PASSWORD", null)));
            }

            if (accessparamObj.has("CUSTOM_MAIL_PASSWORD")) {
               accessparamObj.put("CUSTOM_MAIL_PASSWORD", StrUtil.decryptString(accessparamObj.optString("CUSTOM_MAIL_PASSWORD", null)));
            }

            apiSettings.put("ACCESS_PARAM", accessparamObj.toString());
         } else {
            apiSettings.put("ACCESS_PARAM", apiSettings.get("ACCESS_PARAM_STRING").toString());
            apiSettings.remove("ACCESS_PARAM_STRING");
         }

         apiSettings.put("PROVIDER_ID", providerId);
         JSONObject smsAccount = new JSONObject();
         smsAccount.put("PROVIDER_ID", providerId);
         smsAccount.put("IS_SELECTED", Boolean.TRUE);
         smsAccount.put("NO_OF_SMS_SENT", "0");
         smsSettings.put("PROVIDER_ID", providerId);
         smsSettings.put("API_SETTINGS", apiSettings);
         smsSettings.put("SMS_ACCOUNT", smsAccount);
         String testMobileNumber = request.getParameter("TEST_MOBILE_NO");
         String testMessage = StrUtil.decryptString(request.getParameter("TEST_SMS_CONTENT"));
         String statusMessage = SMSHandler.sendTestSMS(testMobileNumber, testMessage, smsSettings);
         if (statusMessage.equals("ads.common.text.smssent")) {
            status.put("sSTATUS", "ads.admin.server_settings.sms_settings.tested");
            auditStatus.put("sSTATUS", "ads.admin.server_settings.sms_settings.tested");
         } else if (statusMessage != null && statusMessage != "") {
            status.put("eSTATUS", statusMessage);
            auditStatus.put("STATUS_MESSAGE", statusMessage);
            auditStatus.put("eSTATUS", "ads.admin.server_settings.sms_settings.test_sms_failed");
         } else {
            status.put("eSTATUS", "ads.admin.server_settings.sms_settings.test_sms_failed");
            auditStatus.put("eSTATUS", "ads.admin.server_settings.sms_settings.test_sms_failed");
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
         String responseMessage = var13.getMessage();
         if (responseMessage != null && responseMessage != "") {
            status.put("eSTATUS", responseMessage);
         } else {
            status.put("eSTATUS", "ads.admin.server_settings.sms_settings.exception_test_sms");
         }

         auditStatus.put("eSTATUS", "ads.admin.server_settings.sms_settings.exception_test_sms");
         auditStatus.put("ERROR_MESSAGE", var13.getMessage());
      }

      CommonUtil.setResponseText(response, status.toString());
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SendTestSMS");
      auditDetails.put("STATUS", auditStatus);
      SMSHandler.updateAuditDetails(request, auditDetails);
      return null;
   }
}
