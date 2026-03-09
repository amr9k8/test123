package com.manageengine.ads.fw.onpremise.alarm;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.notificationsettings.NotificationSettingsHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.net.InetAddress;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LicenseExpiryAlarm {
   static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject triggerMail(Boolean isAMSEnabled) {
      String licenseBody = null;
      String licenseSubject = null;
      JSONObject status = new JSONObject();

      try {
         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         JSONObject notificationInterval = LicenseManager.getNotificationInterval();
         String licenseTypeCode = licenseDetails.optString("LICENSE_TYPE_CODE", null);
         String expiryDate = licenseDetails.optString("EXPIRY_DATE", null);
         Long daysToExpire = licenseDetails.has("DAYS_TO_EXPIRE") ? licenseDetails.getLong("DAYS_TO_EXPIRE") : null;
         String selfProductName = CommonUtil.getProductName();
         String toAddress = licenseDetails.optString("LICENSE_MAIL_ID", null);
         String mailSent = CommonUtil.getProductParamValue("IS_EXPIRED_MAIL_SENT");
         boolean isExpiredMailSent = mailSent == null ? false : Boolean.parseBoolean(mailSent);
         boolean isMailSent = false;
         if (!licenseTypeCode.equals("F") && isExpiredMailSent) {
            CommonUtil.removeProductParam(CommonUtil.getProductId(), "IS_EXPIRED_MAIL_SENT");
         }

         JSONObject mailSettings = MailHandler.getMailSettings();
         JSONObject settings = new JSONObject();
         String alarmSpecificMailId = NotificationSettingsHandler.getMailIdForNotification("LicenseExpiryNotification", false);
         if (alarmSpecificMailId != null && alarmSpecificMailId.length() > 0) {
            toAddress = toAddress == null ? alarmSpecificMailId : toAddress + "," + alarmSpecificMailId;
         } else if (mailSettings.has("ADMIN_MAIL_ID") && !mailSettings.optString("ADMIN_MAIL_ID").equals(toAddress)) {
            toAddress = toAddress == null ? mailSettings.optString("ADMIN_MAIL_ID", null) : toAddress + "," + mailSettings.optString("ADMIN_MAIL_ID", null);
         }

         settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
         settings.put("TO_ADDRESSES", toAddress);
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         if (licenseTypeCode.equals("R") && !isExpiredMailSent) {
            if (!"never".equalsIgnoreCase(expiryDate)) {
               if (notificationInterval.has(String.valueOf(daysToExpire))) {
                  isMailSent = sendMail(notificationInterval, settings, daysToExpire);
               }
            } else if ("never".equalsIgnoreCase(expiryDate) && isAMSEnabled) {
               JSONObject componentDetails = licenseDetails.has("COMPONENT_DETAILS") ? licenseDetails.getJSONObject("COMPONENT_DETAILS") : new JSONObject();
               JSONObject amsObject = componentDetails.has("AMS")
                  ? new JSONObject(componentDetails.optString("AMS", new JSONObject().toString()))
                  : new JSONObject();
               String amsDaysToExpire = amsObject.has("Expiry") ? (String)amsObject.get("Expiry") : null;
               SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
               Date amsExpiryDate = sdf.parse(amsDaysToExpire);
               Date todaysDate = new Date();
               long diff = amsExpiryDate.getTime() - todaysDate.getTime();
               long days = diff / 86400000L;
               if (days < 0L) {
                  days = -1L;
               }

               if (notificationInterval.has(String.valueOf(days))) {
                  isMailSent = sendMail(notificationInterval, settings, days, true);
               }
            }
         } else if ((licenseTypeCode.equals("F") || licenseTypeCode.equals("T"))
            && !isExpiredMailSent
            && toAddress != null
            && notificationInterval.has(String.valueOf(daysToExpire))) {
            isMailSent = sendMail(notificationInterval, settings, daysToExpire);
         }

         status.put("IS_MAIL_SENT", isMailSent);
         status.put("DAYS_TO_EXPIRE", daysToExpire);
      } catch (Exception var28) {
         out.log(Level.INFO, " ", (Throwable)var28);
      }

      return status;
   }

   private static boolean sendMail(JSONObject notificationInterval, JSONObject settings, Long days, Boolean isAms) {
      boolean isMailSent = false;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         String selfProductName = CommonUtil.getProductName();
         String hostName = InetAddress.getLocalHost().getHostName();
         JSONObject serverDetails = CommonUtil.getServerDetails();
         String productUrl = String.valueOf(serverDetails.get("PRODUCT_URL"));
         JSONObject intervals = notificationInterval.getJSONObject(String.valueOf(days));
         String licenseSubject = isAms ? intervals.optString("SUBJECT_AMS", null) : intervals.optString("SUBJECT", null);
         String licenseBody = isAms ? intervals.optString("CONTENT_AMS", null) : intervals.optString("CONTENT", null);
         settings.put("SUBJECT", MessageFormat.format(rb.getString(licenseSubject), selfProductName, days, productUrl, hostName));
         settings.put(
            "MESSAGE", MessageFormat.format(rb.getString(licenseBody), selfProductName, days, productUrl, hostName, settings.optString("TO_ADDRESSES", null))
         );
         settings.put("ENABLE_HTML_FORMAT", true);
         MailAction.sendMail(settings);
         isMailSent = true;
         if (days == -1L) {
            CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "IS_EXPIRED_MAIL_SENT", "true");
         }
      } catch (Exception var13) {
         out.log(Level.INFO, " ", (Throwable)var13);
      }

      return isMailSent;
   }

   private static boolean sendMail(JSONObject notificationInterval, JSONObject settings, Long days) {
      return sendMail(notificationInterval, settings, days, false);
   }
}
