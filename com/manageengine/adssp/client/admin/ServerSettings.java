package com.manageengine.adssp.client.admin;

import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.manageengine.ads.fw.agent.passwordmanager.PMHandler;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.admin.SecondaryAttributesHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.backup.ADSSPBackupPasswordProvider;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mail.MailServerHandler;
import com.manageengine.adssp.server.metrack.METrackHandler;
import com.manageengine.adssp.server.reports.export.ExportPasswordProvider;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.sms.SMSHandler;
import com.manageengine.adssp.server.sms.SMSHandler.SMS_PROVIDERS;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ServerSettings extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(ServerSettings.class.getName());
   private static volatile ServerSettings instance = null;
   public static final String PROVIDER_SMTP = "SMTP";

   public static ServerSettings getInstance() {
      if (instance == null) {
         synchronized (ServerSettings.class) {
            if (instance == null) {
               instance = new ServerSettings();
            }
         }
      }

      return instance;
   }

   private ServerSettings() {
   }

   public void getMailSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject mailSettings = MailServerHandler.getMailSettings();
         JSONObject serverSettings = new JSONObject();
         serverSettings.put("MAIL_SETTINGS", mailSettings);
         CommonUtil.setResponseJSON(response, serverSettings.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getMailSettings method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public void getNotificationSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject notificationSettings = MailServerHandler.getNotificationSettings();
         JSONObject serverSettings = new JSONObject();
         serverSettings.put("NOTIFICATION_SETTINGS", notificationSettings);
         CommonUtil.setResponseJSON(response, serverSettings.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getNotificationSettings method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public void sendTestMail(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject status = new JSONObject();

      try {
         JSONObject mailSettings = MailHandler.getMailSettings();
         MailServerHandler.sendTestMail(rb.getLocale(), mailSettings);
         status.put("sSTATUS", rb.getString("adssp.admin.server_settings.test_mail_sent_success"));
      } catch (Exception var7) {
         JSONObject responseJSON = new JSONObject(var7.getMessage());
         status.put("eSTATUS", responseJSON.optString("responseMsg", null));
         if (responseJSON.has("isTroubleShooingExists") && responseJSON.optString("isTroubleShooingExists", null).equalsIgnoreCase("true")) {
            status.put("TROUBLESHOOT_ACTION", new JSONArray(new Object[]{"serverSettings"}));
            status.put("TROUBLESHOOT_TEXT", new JSONArray(new Object[]{rb.getString("adssp.common.text.troubleshoot")}));
            status.put("TROUBLESHOOT_STEPS", responseJSON.get("troubleShootingsSteps").toString());
         }
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   private void decryptClientEncryptedMailSettingsKeys(JSONObject mailSettings) throws Exception {
      boolean isModernAuth = mailSettings.optBoolean("IS_MODERN_SMTP_AUTH", false);
      String[] keysToDecrypt = isModernAuth ? new String[]{"CLIENT_KEY", "SECRET_KEY"} : new String[]{"PASSWORD"};
      JSONObject targetObject = isModernAuth ? mailSettings.getJSONObject("CREDENTIAL").getJSONObject("CREDENTIAL_JSON") : mailSettings;

      for (String key : keysToDecrypt) {
         if (targetObject.has(key)) {
            String encryptedKey = targetObject.getString(key);
            String decryptedKey = ClientEncryptionHandler.getPlainText(encryptedKey, false);
            targetObject.put(key, decryptedKey);
         }
      }
   }

   public void setNotificationSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         JSONObject notificationSettings = new JSONObject(request.getParameter("NOTIFICATION_SETTINGS"));
         MailServerHandler.setNotificationSettings(notificationSettings);
         status.put("sSTATUS", rb.getString("adssp.admin.notification_settings.saved_stgs_success"));
      } catch (Exception var6) {
         status.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         LOGGER.log(Level.SEVERE, "Exception in setNotifcationSettings", (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void setMailSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject status = new JSONObject();

      try {
         JSONObject serverSettings = new JSONObject(request.getParameter("SERVER_SETTINGS"));
         JSONObject configurationSettings = serverSettings.getJSONObject("CONFIGURATION_SETTINGS");
         JSONObject authenticationSettings = serverSettings.getJSONObject("AUTHENTICATION_SETTINGS");
         JSONObject mailSettings = JSONUtil.shallowMerge(configurationSettings, authenticationSettings);
         this.decryptClientEncryptedMailSettingsKeys(mailSettings);
         MailServerHandler.setMailSettings(rb.getLocale(), mailSettings);
         SendMailAPI.getInstance().stopSMTPConnection();
         status.put("sSTATUS", rb.getString("adssp.admin.server_settings.saved_stgs_success"));
         ADSSPPersUtil.updateSyMParameter("IS_SMTP_SERVER_CONFIGURED", "true");
      } catch (Exception var9) {
         JSONObject responseJSON = new JSONObject(var9.getMessage());
         status.put("eSTATUS", responseJSON.optString("responseMsg", null));
         if (responseJSON.has("isTroubleShooingExists") && responseJSON.optString("isTroubleShooingExists", null).equalsIgnoreCase("true")) {
            status.put("TROUBLESHOOT_ACTION", new JSONArray(new Object[]{"serverSettings"}));
            status.put("TROUBLESHOOT_TEXT", new JSONArray(new Object[]{rb.getString("adssp.common.text.troubleshoot")}));
            status.put("TROUBLESHOOT_STEPS", responseJSON.get("troubleShootingsSteps").toString());
         }
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void getSMSSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject smsSettings = SMSHandler.getSMSSettings();
         if (!smsSettings.isNull("SELECTED_PROVIDER")) {
            String selectedProvider = smsSettings.optString("SELECTED_PROVIDER", null);
            if (selectedProvider.equalsIgnoreCase("Clickatell")) {
               JSONObject apiSettings = new JSONObject();
               smsSettings.put("API_SETTINGS", apiSettings);
            } else if (selectedProvider.equalsIgnoreCase("custom")) {
               JSONObject apiSettings = smsSettings.getJSONObject("API_SETTINGS");
               JSONObject accessParams = new JSONObject(apiSettings.get("ACCESS_PARAM").toString());
               accessParams.remove("CUSTOM_MAIL_PASSWORD");
               accessParams.remove("SMPP_PASSWORD");
               apiSettings.put("ACCESS_PARAM", accessParams.toString());
            }
         }

         CommonUtil.setResponseJSON(response, smsSettings.toString());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getSMSSettings method :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public void storeMailSettingsInCache(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject status = new JSONObject();

      try {
         JSONObject serverSettings = new JSONObject(request.getParameter("SERVER_SETTINGS"));
         JSONObject configurationSettings = serverSettings.getJSONObject("CONFIGURATION_SETTINGS");
         JSONObject authenticationSettings = serverSettings.getJSONObject("AUTHENTICATION_SETTINGS");
         JSONObject mailSettings = JSONUtil.shallowMerge(configurationSettings, authenticationSettings);
         this.decryptClientEncryptedMailSettingsKeys(mailSettings);
         serverSettings.remove("CONFIGURATION_SETTINGS");
         serverSettings.remove("AUTHENTICATION_SETTINGS");
         serverSettings.put("MAIL_SETTINGS", mailSettings);
         JSONObject parsedMailSettings = MailHandler.parseRequest(mailSettings, request);
         JSONObject credentialJson = parsedMailSettings.getJSONObject("CREDENTIAL").getJSONObject("CREDENTIAL_JSON");
         if (credentialJson.optString("CLIENT_KEY", null) != null && credentialJson.optString("SECRET_KEY", null) != null) {
            UUID uuid = UUID.randomUUID();
            parsedMailSettings.put("QUERY_PARAMS", serverSettings);
            CacheHandler.put("OAUTH_MAIL_SETTING_" + uuid, parsedMailSettings);
            status.put("sSTATUS", rb.getString("ads.admin.server_settings.mail_settings.stored_temp"));
            status.put("UUID", uuid.toString());
         } else {
            status.put("eSTATUS", rb.getString("ads.admin.server_settings.mail_settings.send_failed"));
         }
      } catch (Exception var12) {
         status.put("eSTATUS", rb.getString("ads.admin.server_settings.mail_settings.send_fail") + " " + var12.getMessage());
         LOGGER.log(Level.SEVERE, "Exception in storeMailSettingsInCache method :: " + var12.getMessage(), (Throwable)var12);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, status);
   }

   public JSONObject constructSMSSettings(JSONObject smsSettings, String providerName, Long providerId, Boolean isSendTestSMS) {
      try {
         JSONObject apiSettings = smsSettings.getJSONObject("API_SETTINGS");
         if (providerName.equalsIgnoreCase("Clickatell") && isSendTestSMS) {
            if (!SMSHandler.isSMSServerConfigured(providerId)) {
               throw new Exception("adssp.admin.general.adsearch.save_settings_alert");
            }

            smsSettings = SMSHandler.getSMSSettings();
            apiSettings = smsSettings.getJSONObject("API_SETTINGS");
         }

         if (apiSettings.has("ACCESS_PARAM")) {
            String accessParams;
            if (providerName.equalsIgnoreCase("Custom")) {
               JSONObject accessParamsObj = new JSONObject(apiSettings.get("ACCESS_PARAM").toString());
               if (accessParamsObj.has("CUSTOM_MAIL_PASSWORD")) {
                  accessParamsObj.put("CUSTOM_MAIL_PASSWORD", ClientEncryptionHandler.getPlainText(accessParamsObj.optString("CUSTOM_MAIL_PASSWORD", null)));
               }

               if (accessParamsObj.has("SMPP_PASSWORD")) {
                  accessParamsObj.put("SMPP_PASSWORD", ClientEncryptionHandler.getPlainText(accessParamsObj.optString("SMPP_PASSWORD", null)));
               }

               accessParams = accessParamsObj.toString();
            } else {
               accessParams = providerName.equalsIgnoreCase(SMS_PROVIDERS.GSMModem.toString())
                  ? apiSettings.getJSONObject("ACCESS_PARAM").optString("PORT_NUMBER", null)
                  : apiSettings.get("ACCESS_PARAM").toString();
            }

            apiSettings.put("ACCESS_PARAM", accessParams);
         }

         apiSettings.put("PROVIDER_ID", providerId);
         smsSettings.put("PROVIDER_ID", providerId);
         smsSettings.put("API_SETTINGS", apiSettings);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, " Exception in constructSMSSettings method :: " + var8.getMessage(), (Throwable)var8);
      }

      return smsSettings;
   }

   public void setSMSSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject status = new JSONObject();

      try {
         JSONObject smsSettings = new JSONObject(request.getParameter("SMS_SETTINGS"));
         String providerName = smsSettings.optString("SELECTED_PROVIDER", null);
         Long providerId = SMSHandler.getProviderId(providerName);
         smsSettings = this.constructSMSSettings(smsSettings, providerName, providerId, false);
         JSONObject smsAccount = smsSettings.has("SMS_ACCOUNT") ? smsSettings.getJSONObject("SMS_ACCOUNT") : new JSONObject();
         smsAccount.put("PROVIDER_ID", providerId);
         smsAccount.put("IS_SELECTED", Boolean.TRUE);
         if (!providerName.equalsIgnoreCase("Clickatell")) {
            smsAccount.put("NO_OF_SMS_SENT", "0");
         }

         smsSettings.put("SMS_ACCOUNT", smsAccount);
         SendMailAPI.getSMSSMTPInstance().stopSMTPConnection();
         SMSHandler.setSMSSettings(smsSettings);
         status.put("sSTATUS", rb.getString("adssp.admin.server_settings.sms_settings_success"));
      } catch (Exception var9) {
         status.put("eSTATUS", rb.getString("adssp.admin.server_settings.failed_to_save_stgs"));
         LOGGER.log(Level.SEVERE, " Exception in setSMSSettings method :: " + var9.getMessage(), (Throwable)var9);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void sendTestSMS(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         JSONObject smsSettings = new JSONObject(request.getParameter("SMS_SETTINGS"));
         String providerName = smsSettings.optString("SELECTED_PROVIDER", null);
         Long providerId = SMSHandler.getProviderId(providerName);
         smsSettings = this.constructSMSSettings(smsSettings, providerName, providerId, true);
         if (!providerName.equalsIgnoreCase("Clickatell")) {
            JSONObject smsAccount = new JSONObject();
            smsAccount.put("PROVIDER_ID", providerId);
            smsAccount.put("IS_SELECTED", Boolean.TRUE);
            smsAccount.put("NO_OF_SMS_SENT", "0");
            smsSettings.put("SMS_ACCOUNT", smsAccount);
         }

         String accessParams = smsSettings.getJSONObject("API_SETTINGS").getString("ACCESS_PARAM");
         String testMobileNumber = request.getParameter("TEST_MOBILE_NO");
         String testMessage = request.getParameter("TEST_SMS_CONTENT");
         String statusMessage = sendTestSMS(testMobileNumber, testMessage, smsSettings);
         AuditAPI.notifyDeliveryReport(
            testMobileNumber,
            "ADSelfService Plus Authentication",
            "",
            "adssp.admin.server_settings.test_sms_notification",
            "adssp.reports.audit_report.notification_delivery_report.category.admin",
            "adssp.reports.audit_report.notification_delivery_report.sms",
            statusMessage,
            testMobileNumber
         );
         if (!statusMessage.equals("adssp.common.text.smssent") && !statusMessage.equalsIgnoreCase("adssp.common.text.success")) {
            String type = SMSHandler.getProviderName(providerName, accessParams);
            if (!type.equalsIgnoreCase("SMTP")) {
               JSONObject serverResponseDetails = SMSHandler.getServerResponse(statusMessage, type);
               status.put("eSTATUS", serverResponseDetails.optString("responseMsg", null));
            } else {
               status.put("eSTATUS", statusMessage);
            }
         } else {
            SendMailAPI.getSMSSMTPInstance().stopSMTPConnection();
            SMSHandler.setSMSSettings(smsSettings);
            status.put("sSTATUS", "adssp.admin.server_settings.test_sms_sent_success");
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, " Exception in sendTestSMS method :: " + var13.getMessage(), (Throwable)var13);
         status.put("eSTATUS", var13.getMessage());
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public static String sendTestSMS(String mobileNos, String msg, JSONObject smsSettings) {
      String statusMessage = "";

      try {
         if (!smsSettings.isNull("SELECTED_PROVIDER")) {
            String selectedProvider = smsSettings.optString("SELECTED_PROVIDER", null);
            JSONObject accDetails = smsSettings.getJSONObject("SMS_ACCOUNT");
            String errorStatus = SMSHandler.getCreditAvailableErrorStatus(selectedProvider, msg, accDetails);
            if (errorStatus != null) {
               statusMessage = errorStatus;
            } else {
               Class classToInvoke = null;
               JSONArray providers = smsSettings.getJSONArray("PROVIDERS");

               for (int i = 0; i < providers.length(); i++) {
                  JSONObject provider = providers.getJSONObject(i);
                  if (selectedProvider.equals(provider.optString("PROVIDER_NAME", null))) {
                     classToInvoke = Class.forName(SMSHandler.getProviderClass(provider.optString("PROVIDER_NAME", null)).trim());
                  }
               }

               Properties providerProps = new Properties();
               JSONObject apiSettings = smsSettings.getJSONObject("API_SETTINGS");
               Iterator keys = apiSettings.keys();

               while (keys.hasNext()) {
                  String key = (String)keys.next();
                  Object val = apiSettings.get(key);
                  providerProps.put(key, val != null ? val : "");
               }

               JSONObject proxySet = ProxyHandler.getProxySettings();
               if (proxySet != null) {
                  Properties proxySettings = com.manageengine.ads.fw.util.JSONUtil.getProperties(proxySet);
                  if (!proxySettings.isEmpty()) {
                     providerProps.put("PROXY_SETTINGS", proxySettings);
                  }
               }

               Properties msgProps = new Properties();
               msgProps.put("NUMBERS", new String[]{mobileNos});
               msgProps.put("MESSAGE", msg);
               SendMailAPI.getSMSSMTPInstance().stopSMTPConnection();
               HashMap prop = SMSHandler.sendSMS(classToInvoke, providerProps, msgProps);
               String result = (String)prop.get("statusMessage");
               if (result != null && result.equals("adssp.common.text.smssent")) {
                  statusMessage = "adssp.common.text.success";
               } else if (!selectedProvider.equalsIgnoreCase("SMTP")) {
                  JSONObject serverResponseDetails = SMSHandler.getServerResponse(result, selectedProvider);
                  statusMessage = serverResponseDetails.optString("responseMsg", null);
               }

               boolean isMsgSent = (Boolean)prop.get("isMsgSent");
               if (isMsgSent) {
                  SMSHandler.setSMSSentCount(selectedProvider, msg, accDetails);
               }
            }
         } else {
            statusMessage = "adssp.admin.server_settings.no_provider_configured";
         }
      } catch (Exception var17) {
         LOGGER.log(Level.INFO, "Exception in sendTestSMS:" + var17);
      }

      return statusMessage;
   }

   public void getMailMobileAttributes(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject returnObj = new JSONObject();
         JSONArray domainList = DomainHandler.getDomainListObject();
         String defaultDomain = DomainHandler.getDefaultDomain();
         returnObj.put("CONFIGURED_DOMAINS", domainList);
         returnObj.put("DEFAULT_DOMAIN", defaultDomain);
         returnObj.put("MAIL_ATTRIBUTES", SecondaryAttributesHandler.getAttributeDetailsFromDomainList(domainList));
         CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getMailMobileAttributes method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public void setMailMobileAttributes(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         JSONObject attributeDetails = new JSONObject(request.getParameter("ATTRIBUTE_DETAILS"));
         JSONArray changedDomains = new JSONArray(request.getParameter("CHANGED_DOMAINS"));
         if (!PrivilegeAuthorizer.isAuthorizedDomains(changedDomains)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         SecondaryAttributesHandler.setMailMobileAttributes(attributeDetails, changedDomains, status);
         if (!status.has("eSTATUS")) {
            status.put("sSTATUS", "adssp.admin.server.saved_success");
         }
      } catch (ADSSPException var6) {
         LOGGER.log(Level.SEVERE, "Exception in setMailMobileAttributes method :: " + var6.getMessage(), (Throwable)var6);
         status.put("eSTATUS", var6.getMessage());
      } catch (Exception var7) {
         status.put("eSTATUS", "adssp.admin.server.save_error");
         LOGGER.log(Level.SEVERE, "Exception in setMailMobileAttributes method :: " + var7.getMessage(), (Throwable)var7);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void alterMailMobileAttributes(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         String action = request.getParameter("ACTION");
         String domainName = request.getParameter("DOMAIN_NAME");
         String attribType = request.getParameter("ATTRIBUTE_TYPE");
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if ("addAttribute".equals(action)) {
            String attrib_name = request.getParameter("ATTRIBUTE_NAME");
            SecondaryAttributesHandler.addAttribute(domainName, attribType, attrib_name);
         } else if ("delAttribute".equals(action)) {
            String attributeID = request.getParameter("ATTRIBUTE_ID");
            Long id = Long.parseLong(attributeID);
            SecondaryAttributesHandler.deleteAttribute(id, domainName);
         } else if ("toggleStatus".equals(action)) {
            String attrId = request.getParameter("ATTRIBUTE_ID");
            Boolean isEnabled = Boolean.parseBoolean(request.getParameter("IS_ENABLED"));
            SecondaryAttributesHandler.toggleAttributeStatus(attrId, isEnabled, domainName, attribType);
         } else if ("setOrder".equals(action)) {
            JSONArray attribOrder = new JSONArray(request.getParameter("ATTRIBUTE_IN_ORDER"));
            SecondaryAttributesHandler.setAttributeOrder(attribOrder, domainName);
         }

         status.put("sSTATUS", "adssp.admin.server.saved_success");
         status.put("MAIL_MOB_ATTRIBUTES", SecondaryAttributesHandler.getAttributeDetails(domainName));
      } catch (ADSSPException var9) {
         LOGGER.log(Level.SEVERE, "Exception in setMailMobileAttributes method :: " + var9.getMessage(), (Throwable)var9);
         status.put("eSTATUS", var9.getMessage());
      } catch (Exception var10) {
         status.put("eSTATUS", "adssp.admin.server.save_error");
         LOGGER.log(Level.SEVERE, "Exception in alterMailMobileAttributes method :: " + var10.getMessage(), (Throwable)var10);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void getAccessKey(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObject = new JSONObject();
         String accessKey = PMHandler.getSyncAgentAccessKey(false);
         responseObject.put("ACCESS_KEY", accessKey);
         CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurs at getAccessKey method :: " + var5.getMessage());
      }
   }

   public void regenerateAccessKey(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         if (!StrUtil.isEmpty(PMHandler.getSyncAgentAccessKey(true))) {
            responseObject.put("sSTATUS", "adssp.admin.passwordsync.access_key.generate_success");
         } else {
            responseObject.put("eSTATUS", "adssp.admin.passwordsync.access_key.generate_failed");
         }
      } catch (Exception var5) {
         responseObject.put("eSTATUS", "adssp.admin.passwordsync.access_key.generate_failed");
         LOGGER.log(Level.SEVERE, "Exception occurs at regenerateAccessKey method :: " + var5.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   private static boolean isPasswordRequirementsFailed(JSONObject result, String password) throws Exception {
      new JSONObject();
      JSONObject checkKeys = PPEHandler.validatePrivacySettingsPassword(password);
      result.put("validatePassword", checkKeys);
      boolean passReqfailed = false;

      for (String key : checkKeys.keySet()) {
         boolean value = checkKeys.getBoolean(key);
         passReqfailed |= value;
      }

      return passReqfailed;
   }

   public void savePrivacySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObj = new JSONObject();
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObj);
         JSONObject dataSecuritySettings = new JSONObject(requestObj.getString("DATA_SECURITY_SETTINGS"));
         Long defaultAdminLoginId = TechnicianUtil.getDefaultAdminLoginId();
         boolean isExportPasswordChanged = false;
         boolean isDBbackupPasswordChanged = false;
         String reportPassword = ClientEncryptionHandler.getPlainText(dataSecuritySettings.optString("exportReportPassword"));
         String backupArchivePassword = ClientEncryptionHandler.getPlainText(dataSecuritySettings.optString("backupArchivePassword"));
         if (dataSecuritySettings.optBoolean("protectExportData") && !StringUtil.isEmpty(reportPassword)) {
            JSONObject result = new JSONObject();
            if (isPasswordRequirementsFailed(result, reportPassword)) {
               responseObj.put("failedReportPasswordRequirements", result.getJSONObject("validatePassword"));
               throw new ADSSPException("adssp.admin.privacy_settings.report_password.pwd_req_report");
            }

            isExportPasswordChanged = true;
         }

         if (dataSecuritySettings.optBoolean("customizeDBBackupPassword") && !StringUtil.isEmpty(backupArchivePassword)) {
            JSONObject result = new JSONObject();
            if (isPasswordRequirementsFailed(result, backupArchivePassword)) {
               responseObj.put("failedDBbackupPasswordRequirements", result.getJSONObject("validatePassword"));
               throw new ADSSPException("adssp.admin.privacy_settings.report_password.pwd_req_db_backup");
            }

            isDBbackupPasswordChanged = true;
         }

         if (!dataSecuritySettings.optBoolean("protectExportData")) {
            ExportPasswordProvider.removeConfiguredPassword(defaultAdminLoginId);
         } else if (isExportPasswordChanged) {
            ExportPasswordProvider.setPassword(defaultAdminLoginId, reportPassword);
         }

         if (!dataSecuritySettings.optBoolean("customizeDBBackupPassword")) {
            ADSSPBackupPasswordProvider.clearCustomPassword();
         } else if (isDBbackupPasswordChanged) {
            ADSSPBackupPasswordProvider.setPassword(backupArchivePassword);
         }

         try {
            long sIDMETrack = PersistenceUtil.getIDByNameForSchedule("METrack");
            METrackHandler.changeSchedulerStatus(sIDMETrack, requestObj.optBoolean("usageStatistics"));
         } catch (Exception var14) {
            LOGGER.log(Level.SEVERE, "Exception occurs because of METrack is not Created " + var14.getMessage(), (Throwable)var14);
         }

         ADSSPPersUtil.updateSyMParameter("USAGE_STATISTICS", String.valueOf(requestObj.optBoolean("usageStatistics")));
         responseObj.put("sSTATUS", "adssp.admin.privacy_settings.saved_stgs_success");
      } catch (ADSSPException var15) {
         responseObj.put("eSTATUS", var15.getMessage());
         LOGGER.log(Level.SEVERE, "::Exception message::" + rb.getString(var15.getMessage()));
      } catch (Exception var16) {
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         LOGGER.log(Level.SEVERE, "::Exception message::" + var16.getMessage(), (Throwable)var16);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getPrivacySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         Long defaultAdminLoginId = TechnicianUtil.getDefaultAdminLoginId();
         responseObject.put("isReportPasswordSet", ExportPasswordProvider.isPasswordSet(defaultAdminLoginId));
         responseObject.put("isDBBackupPasswordSet", ADSSPBackupPasswordProvider.getPassword() != null);
         String usageStat = ADSSPPersUtil.getSyMParameter("USAGE_STATISTICS");
         responseObject.put("usageStatistics", usageStat == null ? Boolean.TRUE : Boolean.parseBoolean(usageStat));
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting general details : " + var6.getMessage(), (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
