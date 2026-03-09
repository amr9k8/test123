package com.manageengine.ads.fw.mail;

import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.oauth.OAuthSettingAPI;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.UUID;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class MailSettingsAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile MailSettingsAPI instance = null;

   public static MailSettingsAPI getInstance() {
      if (instance == null) {
         synchronized (MailSettingsAPI.class) {
            if (instance == null) {
               instance = new MailSettingsAPI();
            }
         }
      }

      return instance;
   }

   public String getMailSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject mailSettings = new JSONObject();

      try {
         mailSettings.put("MAIL_SETTINGS", MailHandler.getSettings());
         CommonUtil.setResponseJSON(response, mailSettings.toString());
         JSONObject auditDetails = new JSONObject();
         auditDetails.put("AUDIT_NAME", "GetMailSettings");
         auditDetails.put("RESPONSE", mailSettings);
         MailHandler.updateAuditDetails(request, auditDetails);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public String sendTestMail(HttpServletRequest request, HttpServletResponse response) {
      JSONObject auditStatus = new JSONObject();

      JSONObject status;
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject queryParams = new JSONObject(request.getParameter("MAIL_PROPERTIES"));
         JSONObject serverProps = MailHandler.parseRequest(queryParams, request);
         status = MailHandler.sendTestMail(serverProps, queryParams, rb);
         if (status.has("sSTATUS")) {
            auditStatus.put("sSTATUS", "ads.admin.server_settings.mail_settings.sent_success");
         } else {
            auditStatus.put("eSTATUS", "ads.admin.server_settings.mail_settings.send_fail");
            auditStatus.put("ERROR_MESSAGE", status.optString("eSTATUS"));
         }
      } catch (Exception var8) {
         status = new JSONObject().put("eSTATUS", var8.getMessage());
         auditStatus.put("eSTATUS", "ads.admin.server_settings.mail_settings.send_fail");
         auditStatus.put("ERROR_MESSAGE", var8.getMessage());
      }

      CommonUtil.setResponseText(response, status.toString());
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SendTestMail");
      auditDetails.put("STATUS", auditStatus);
      MailHandler.updateAuditDetails(request, auditDetails);
      return null;
   }

   public String saveMailSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject auditStatus = new JSONObject();

      JSONObject status;
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject queryParams = new JSONObject(request.getParameter("MAIL_PROPERTIES"));
         JSONObject mailSetting = MailHandler.parseRequest(queryParams, request);
         if (CommonUtil.isFIPSModeEnabled() && !MailHandler.isValidFIPSProtocol(mailSetting.optString("CONNECTION_SECURITY"))) {
            status = new JSONObject().put("eSTATUS", "ads.admin.mail_settings.non_fips_compliant_protocol_selected_error_msg");
            auditStatus.put("eSTATUS", "ads.admin.mail_settings.non_fips_compliant_protocol_selected_error_msg");
            auditStatus.put("ERROR_MESSAGE", status.optString("eSTATUS"));
         } else {
            status = MailHandler.sendTestMailAndSaveSettings(mailSetting, queryParams, rb);
            if (status.has("sSTATUS")) {
               auditStatus.put("sSTATUS", "ads.admin.server_settings.mail_settings.success");
            } else {
               auditStatus.put("eSTATUS", "ads.admin.server_settings.mail_settings.fail");
               auditStatus.put("ERROR_MESSAGE", status.optString("eSTATUS"));
            }
         }
      } catch (Exception var8) {
         status = new JSONObject().put("eSTATUS", var8.getMessage());
         auditStatus.put("eSTATUS", "ads.admin.server_settings.mail_settings.fail");
         auditStatus.put("ERROR_MESSAGE", var8.getMessage());
      }

      CommonUtil.setResponseText(response, status.toString());
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SaveMailSettings");
      auditDetails.put("STATUS", auditStatus);
      MailHandler.updateAuditDetails(request, auditDetails);
      return null;
   }

   public String getMailSettingsStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject queryParams = JSONUtil.convertRequestToJSON(request);
      JSONObject responseObj = new JSONObject();
      JSONObject auditStatus = new JSONObject();
      if (queryParams.has("UUID")) {
         String uuid = queryParams.getString("UUID");

         try {
            responseObj = OAuthSettingAPI.getOAuthSettingStatus(uuid);
         } catch (Exception var8) {
            responseObj.put("STATUS", false);
            responseObj.put("MESSAGE", var8.getMessage());
         }
      } else {
         responseObj.put("STATUS", false);
         responseObj.put("MESSAGE", "ads.oauth.error.required_parameters_missing");
      }

      if (responseObj.optBoolean("STATUS")) {
         auditStatus.put("sSTATUS", "ads.admin.server_settings.mail_settings.success");
      } else {
         auditStatus.put("eSTATUS", "ads.admin.server_settings.mail_settings.fail");
         auditStatus.put("ERROR_MESSAGE", responseObj.optString("MESSAGE"));
      }

      CommonUtil.setResponseJSON(response, responseObj);
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SaveMailSettings");
      auditDetails.put("STATUS", auditStatus);
      MailHandler.updateAuditDetails(request, auditDetails);
      return null;
   }

   public String storeAppDetailsInCache(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject queryParams = new JSONObject(request.getParameter("MAIL_PROPERTIES"));
      JSONObject mailStatus = new JSONObject();

      try {
         JSONObject serverProps = MailHandler.parseRequest(queryParams, request);
         JSONObject credjson = serverProps.getJSONObject("CREDENTIAL").getJSONObject("CREDENTIAL_JSON");
         if (credjson.getString("CLIENT_KEY") != null && credjson.getString("SECRET_KEY") != null) {
            UUID uuid = UUID.randomUUID();
            serverProps.put("QUERY_PARAMS", queryParams);
            CacheHandler.put("OAUTH_MAIL_SETTING_" + uuid, serverProps);
            mailStatus.put("sSTATUS", rb.getString("ads.admin.server_settings.mail_settings.stored_temp"));
            mailStatus.put("UUID", uuid.toString());
         } else {
            mailStatus.put("eSTATUS", rb.getString("ads.admin.server_settings.mail_settings.send_failed"));
         }
      } catch (Exception var9) {
         mailStatus.put("eSTATUS", rb.getString("ads.admin.server_settings.mail_settings.send_fail") + " " + rb.getString(var9.getMessage()));
         var9.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, mailStatus);
      return null;
   }
}
