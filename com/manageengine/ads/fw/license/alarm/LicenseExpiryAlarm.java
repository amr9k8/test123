package com.manageengine.ads.fw.license.alarm;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.license.LicenseAdapter;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.notificationsettings.NotificationSettingsHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.HtmlUtil;
import com.me.tools.zcutil.ZCUtil;
import java.net.InetAddress;
import java.text.MessageFormat;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LicenseExpiryAlarm {
   static Logger out = Logger.getLogger("ADSLogger");
   private static Long amsExpiryDays = null;

   public static JSONObject constructMail() {
      JSONObject status = new JSONObject();

      try {
         out.log(Level.INFO, "License Expiry Task");
         Boolean isAMSEnabled = false;
         if (CommonUtil.getProductParamValue("IS_AMS_ENABLED") != null) {
            isAMSEnabled = Boolean.parseBoolean(CommonUtil.getProductParamValue("IS_AMS_ENABLED"));
         }

         status = constructMail(isAMSEnabled);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
      }

      return status;
   }

   public static JSONObject constructMail(Boolean isAMSEnabled) {
      String licenseBody = null;
      String licenseSubject = null;
      JSONObject status = new JSONObject();

      try {
         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         JSONObject notificationInterval = LicenseManager.getNotificationInterval();
         if (notificationInterval == null) {
            status.put("IS_MAIL_SENT", false);
            return status;
         }

         String licenseTypeCode = licenseDetails.optString("LICENSE_TYPE_CODE", null);
         String expiryDate = licenseDetails.optString("EXPIRY_DATE", null);
         Long daysToExpire = licenseDetails.has("DAYS_TO_EXPIRE") ? licenseDetails.getLong("DAYS_TO_EXPIRE") : null;
         String selfProductName = CommonUtil.getProductName();
         String toAddress = licenseDetails.optString("LICENSE_MAIL_ID", null);
         String mailSent = CommonUtil.getProductParamValue("IS_EXPIRED_MAIL_SENT");
         boolean isExpiredMailSent = mailSent == null ? false : Boolean.parseBoolean(mailSent);
         boolean isMailSent = false;
         if (expiryDate != null && expiryDate.equalsIgnoreCase("never") && isAMSEnabled) {
            amsExpiryDays = daysToExpire;
         }

         Long expiryDay = getNotificationDay(notificationInterval, daysToExpire);
         if (!licenseTypeCode.equals("F") && isExpiredMailSent && daysToExpire != -1L) {
            CommonUtil.removeProductParam(CommonUtil.getProductId(), "IS_EXPIRED_MAIL_SENT");
            isExpiredMailSent = false;
         }

         JSONObject mailSettings = MailHandler.getMailSettings();
         JSONObject settings = new JSONObject();
         String alarmSpecificMailId = NotificationSettingsHandler.getMailIdForNotification("LicenseExpiryNotification", false);
         if (alarmSpecificMailId != null && alarmSpecificMailId.length() > 0) {
            toAddress = alarmSpecificMailId;
         } else {
            if (mailSettings.has("ADMIN_MAIL_ID") && !mailSettings.optString("ADMIN_MAIL_ID").equals(toAddress)) {
               toAddress = toAddress == null ? mailSettings.optString("ADMIN_MAIL_ID", null) : toAddress + "," + mailSettings.optString("ADMIN_MAIL_ID", null);
            }

            String licenseAdmin = CommonUtil.getProductParamValue("LICENSE_ADMIN_MAIL");
            if (licenseAdmin != null) {
               toAddress = licenseAdmin;
            }
         }

         settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
         settings.put("TO_ADDRESSES", toAddress);
         if (licenseTypeCode.equals("R") && !isExpiredMailSent && expiryDay != null) {
            if (!"never".equalsIgnoreCase(expiryDate)) {
               isMailSent = sendMail(notificationInterval, settings, expiryDay);
            } else if ("never".equalsIgnoreCase(expiryDate) && isAMSEnabled) {
               isMailSent = sendMail(notificationInterval, settings, expiryDay, true);
            }
         } else if ((licenseTypeCode.equals("T") || licenseTypeCode.equals("F")) && !isExpiredMailSent && toAddress != null && expiryDay != null) {
            isMailSent = sendMail(notificationInterval, settings, expiryDay);
         }

         status.put("IS_MAIL_SENT", isMailSent);
         status.put("DAYS_TO_EXPIRE", daysToExpire);
      } catch (Exception var19) {
         out.log(Level.INFO, " ", (Throwable)var19);
      }

      return status;
   }

   private static boolean sendMail(JSONObject notificationInterval, JSONObject settings, Long days, Boolean isAms) {
      boolean isMailSent = false;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getProductLocale());
         String selfProductName = CommonUtil.getProductName();
         String productDisplayName = CommonUtil.getProductDisplayName();
         String hostName = InetAddress.getLocalHost().getHostName();
         JSONObject intervals = notificationInterval.getJSONObject(String.valueOf(days));
         String licenseSubject = isAms ? intervals.optString("SUBJECT_AMS", null) : intervals.optString("SUBJECT", null);
         String licenseBody = isAms ? intervals.optString("CONTENT_AMS", null) : intervals.optString("CONTENT", null);
         Long daysToExpire = isAms ? amsExpiryDays : LicenseManager.getLicenseDetails().getLong("DAYS_TO_EXPIRE");
         if (CommonUtil.getProductParamValue("IS_LIC_EXPIRY_TEMPLATE_ENABLED") != null
            && CommonUtil.getProductParamValue("IS_LIC_EXPIRY_TEMPLATE_ENABLED").equals("true")) {
            Long templateId = isAms ? intervals.getLong("TEMPLATE_ID_AMS") : intervals.getLong("TEMPLATE_ID");
            JSONObject params = new JSONObject();
            JSONObject serverDetails = CommonUtil.getServerDetails();
            params.put("PRODUCT", productDisplayName);
            params.put("DAYS", daysToExpire);
            params.put("PRODUCT_URL", serverDetails.optString("PRODUCT_URL"));
            params.put("SUPPORT_MAIL", rb.getString("ads.common.text.email"));
            params.put(
               "QUOTE_URL",
               MessageFormat.format(
                  rb.getString("ads.common.link.get_quote_link"),
                  new ZCUtil().getCreatorId(),
                  CommonUtil.getProductDetails().getProperty("product.build_type", "Standalone")
               )
            );
            params.put(
               "AMS_RENEWAL_LINK",
               MessageFormat.format(
                  rb.getString("ads.common.link.get_ams_renewal_link"),
                  new ZCUtil().getCreatorId(),
                  CommonUtil.getProductDetails().getProperty("product.build_type", "Standalone")
               )
            );
            String customTemplateCriteria = null;
            LicenseAdapter licenseAdapter = (LicenseAdapter)ObjectFactory.getInstance().getImpl("LICENSE_ADAPTER");
            if (licenseAdapter != null) {
               customTemplateCriteria = licenseAdapter.getCustomTemplateCriteria();
            }

            licenseBody = HtmlUtil.constructTemplate(params, templateId, customTemplateCriteria);
            settings.put("MESSAGE", licenseBody);
         } else {
            settings.put(
               "MESSAGE",
               MessageFormat.format(
                  rb.getString(licenseBody),
                  productDisplayName,
                  daysToExpire,
                  CommonUtil.getProductURL(selfProductName),
                  hostName,
                  settings.optString("TO_ADDRESSES", null)
               )
            );
         }

         out.log(Level.INFO, "Remaining days for license expiry: " + daysToExpire);
         settings.put(
            "SUBJECT",
            MessageFormat.format(rb.getString(licenseSubject), productDisplayName, daysToExpire, CommonUtil.getProductURL(selfProductName), hostName)
         );
         settings.put("ENABLE_HTML_FORMAT", true);
         MailAction.sendMail(settings);
         isMailSent = true;
         LicenseManager.setSentExpiryMail(days);
         if (daysToExpire == -1L) {
            CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "IS_EXPIRED_MAIL_SENT", "true");
         }
      } catch (Exception var18) {
         out.log(Level.INFO, " ", (Throwable)var18);
      }

      return isMailSent;
   }

   private static boolean sendMail(JSONObject notificationInterval, JSONObject settings, Long days) {
      return sendMail(notificationInterval, settings, days, false);
   }

   private static Long getNotificationDay(JSONObject notificationInterval, Long daysToExpire) {
      Long notificationDay = null;

      try {
         if (notificationInterval.has(String.valueOf(daysToExpire))
            && notificationInterval.getJSONObject(String.valueOf(daysToExpire)).getBoolean("IS_ENABLED")) {
            return daysToExpire;
         }

         Long minday = Long.MAX_VALUE;
         Iterator<?> keys = notificationInterval.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            JSONObject notificationDetails = notificationInterval.getJSONObject(key);
            Long days = Long.parseLong(key, 10);
            if (!notificationDetails.getBoolean("IS_MAIL_SENT") && days > daysToExpire && days < minday && notificationDetails.getBoolean("IS_ENABLED")) {
               minday = days;
               notificationDay = days;
            }
         }

         if (notificationDay != null && notificationDay != daysToExpire && notificationInterval.has(String.valueOf(daysToExpire))) {
            notificationDay = daysToExpire;
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return notificationDay;
   }
}
