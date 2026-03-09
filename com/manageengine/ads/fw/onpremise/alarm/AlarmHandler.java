package com.manageengine.ads.fw.onpremise.alarm;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.notificationsettings.NotificationSettingsHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.securityhardening.SecurityHardeningHandler;
import com.manageengine.ads.fw.sms.SMSHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.text.MessageFormat;
import java.util.Map;
import java.util.Properties;
import org.json.JSONObject;

public class AlarmHandler {
   public static String getProductURL(String hostName) {
      String confFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
      Properties props = StartupUtil.getProperties(confFile);
      String protocol = (String)props.get("PROTOCOL");
      int port = Integer.parseInt((String)props.get("PORT"));
      return CommonUtil.constructURL(protocol, hostName, port).toString();
   }

   public static JSONObject getMailSettings(JSONObject alarmSettings, boolean isDownTime) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      String hostName = CommonUtil.getProductHostName();
      String productAccessURL = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getProductAccessUrl();
      String productURL = getProductURL(hostName);
      String toAddress = null;
      String selfProductName = CommonUtil.getProductName();
      JSONObject settings = new JSONObject();
      String alarmSubject = alarmSettings.optString("SUBJECT", null);
      String alarmBody = alarmSettings.optString("CONTENT", null);
      JSONObject mailSettings = MailHandler.getMailSettings();
      boolean isHtmlFormat = true;
      if (mailSettings.has("ENABLE_HTML_FORMAT") && !mailSettings.getBoolean("ENABLE_HTML_FORMAT")) {
         alarmBody = alarmBody + "_plain_text";
         isHtmlFormat = false;
      }

      String notificationType = isDownTime ? "DownTimeNotification" : "ServerUpNotification";
      String alarmSpecificMailId = NotificationSettingsHandler.getMailIdForNotification(notificationType, false);
      if (alarmSpecificMailId != null && alarmSpecificMailId.length() > 0) {
         toAddress = alarmSpecificMailId;
      } else if (mailSettings.has("ADMIN_MAIL_ID")) {
         toAddress = mailSettings.optString("ADMIN_MAIL_ID", null);
      } else {
         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         toAddress = licenseDetails.optString("LICENSE_MAIL_ID", null);
      }

      String supportMailId = rb.getString("ads.common.text.email");
      String logSupportLink = rb.getString("ads.common.link.log_support_link");
      if (toAddress != null) {
         settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
         settings.put("TO_ADDRESSES", toAddress);
         String securityAlertBanner = "";
         if (alarmSettings.optBoolean("ADD_SECURITY_ALERT_BANNER") && FeatureUtil.isFeatureEnabled("SECURITY_HARDENING")) {
            securityAlertBanner = SecurityHardeningHandler.getSecurityAlertBanner(isHtmlFormat);
         }

         if (HAHandler.isHAEnabled()) {
            alarmBody = alarmBody + "_ha";
            alarmSubject = alarmSubject + "_ha";
            String haServerType = HAHandler.getHAServerType().equalsIgnoreCase("MASTER")
               ? rb.getString("ads.common.text.primary_server")
               : rb.getString("ads.common.text.standby_server");
            settings.put("SUBJECT", MessageFormat.format(rb.getString(alarmSubject), selfProductName, haServerType));
            settings.put(
               "MESSAGE",
               MessageFormat.format(
                  rb.getString(alarmBody),
                  selfProductName,
                  hostName,
                  haServerType,
                  productURL,
                  productAccessURL,
                  supportMailId,
                  logSupportLink,
                  securityAlertBanner
               )
            );
         } else if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            alarmBody = alarmBody + "_loadbalancing";
            alarmSubject = alarmSubject + "_loadbalancing";
            Map<String, Object> currNode = ClusterUtil.getCurrentNodeDetails();
            productAccessURL = currNode.get("NODE_PROTOCOL") + "://" + currNode.get("NODE_IP") + ":" + currNode.get("NODE_PORT");
            settings.put("SUBJECT", MessageFormat.format(rb.getString(alarmSubject), selfProductName));
            settings.put(
               "MESSAGE",
               MessageFormat.format(
                  rb.getString(alarmBody),
                  selfProductName,
                  hostName,
                  productAccessURL,
                  ClusterUtil.getCurrNodeName(),
                  supportMailId,
                  logSupportLink,
                  securityAlertBanner
               )
            );
         } else {
            settings.put("SUBJECT", MessageFormat.format(rb.getString(alarmSubject), selfProductName));
            settings.put(
               "MESSAGE",
               MessageFormat.format(rb.getString(alarmBody), selfProductName, hostName, productAccessURL, supportMailId, logSupportLink, securityAlertBanner)
            );
         }
      } else {
         settings = null;
      }

      return settings;
   }

   public static JSONObject getSMSSettings(JSONObject alarmSettings) throws Exception {
      JSONObject smsSettings = null;
      ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
      if (productData != null) {
         String mobileNo = productData.getDowntimeAdminContact();
         if (mobileNo != null && !mobileNo.isEmpty()) {
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            String alarmBody = alarmSettings.optString("CONTENT", null);
            smsSettings = new JSONObject();
            JSONObject settings = SMSHandler.getSMSSettings();
            smsSettings.put("MOBILE_NUMBER", mobileNo);
            smsSettings.put("CLASS_TO_INVOKE", SMSHandler.getClassToInvoke(settings));
            smsSettings.put("PROVIDER_PROPS", SMSHandler.getProvierProps(settings));
            String supportMailId = rb.getString("ads.common.text.email");
            String logSupportLink = rb.getString("ads.common.link.log_support_link");
            String hostName = CommonUtil.getProductHostName();
            String productAccessURL = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getProductAccessUrl();
            String productURL = getProductURL(hostName);
            String selfProductName = CommonUtil.getProductName();
            if (HAHandler.isHAEnabled()) {
               alarmBody = alarmBody + "_ha";
               String haServerType = HAHandler.getHAServerType().equalsIgnoreCase("MASTER")
                  ? rb.getString("ads.common.text.primary_server")
                  : rb.getString("ads.common.text.standby_server");
               smsSettings.put(
                  "MESSAGE",
                  MessageFormat.format(
                     rb.getString(alarmBody), selfProductName, hostName, haServerType, productURL, productAccessURL, supportMailId, logSupportLink
                  )
               );
            } else if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
               alarmBody = alarmBody + "_loadbalancing";
               Map<String, Object> currNode = ClusterUtil.getCurrentNodeDetails();
               productAccessURL = currNode.get("NODE_PROTOCOL") + "://" + currNode.get("NODE_IP") + ":" + currNode.get("NODE_PORT");
               smsSettings.put(
                  "MESSAGE",
                  MessageFormat.format(
                     rb.getString(alarmBody), selfProductName, hostName, productAccessURL, ClusterUtil.getCurrNodeName(), supportMailId, logSupportLink
                  )
               );
            } else {
               smsSettings.put(
                  "MESSAGE", MessageFormat.format(rb.getString(alarmBody), selfProductName, hostName, productAccessURL, supportMailId, logSupportLink)
               );
            }
         }
      }

      return smsSettings;
   }
}
