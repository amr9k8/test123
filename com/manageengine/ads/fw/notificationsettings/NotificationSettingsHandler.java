package com.manageengine.ads.fw.notificationsettings;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.manageengine.ads.fw.instanotification.InstaNotificationHandler;
import com.manageengine.ads.fw.onpremise.alarm.DownTimeAlarm;
import com.manageengine.ads.fw.onpremise.alarm.ServerUpTimeAlarm;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotificationSettingsHandler {
   public static final String ADS_PRODUCT_NOTIFICATION_SETTINGS = "ADSProductNotificationSettings";
   public static final String ADS_DOWNTIME_SETTINGS = "ADSDownTimeSettings";
   public static final String ADS_LICENSE_EXPIRATION = "ADSLicenseExpiration";
   public static final String LICENSE_EXPIRY_NOTIFICATION = "LicenseExpiryNotification";
   public static final String DOWN_TIME_NOTIFICATION = "DownTimeNotification";
   public static final String SERVER_UP_NOTIFICATION = "ServerUpNotification";
   public static final String FORCE_PASSWORD_RESET_NOTIFICATION = "ADSForcePasswordResetNotification";
   public static final String INCLUDE_ALL_ADMINS = "INCLUDE_ALL_ADMINS";
   public static final String MAIL_IDS = "MAIL_IDS";
   public static final String MAIL = "MAIL";
   public static final String SMS = "SMS";
   private static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject getNotificationSettings() {
      JSONObject notificationSettings = new JSONObject();

      try {
         notificationSettings.put("PRODUCT_ID", CommonUtil.getProductId());
         JSONObject downTimeMailSettings = DownTimeAlarm.getDownTimeSettings(CommonUtil.getProductName(), "MAIL");
         JSONObject downTimeSMSSettings = DownTimeAlarm.getDownTimeSettings(CommonUtil.getProductName(), "SMS");
         JSONObject serverUpMailSettings = ServerUpTimeAlarm.getUpTimeSettings(CommonUtil.getProductName(), "MAIL");
         JSONObject serverUpSMSSettings = ServerUpTimeAlarm.getUpTimeSettings(CommonUtil.getProductName(), "SMS");
         if (downTimeMailSettings != null && serverUpMailSettings != null) {
            notificationSettings.put(
               "IS_MAIL_ENABLED", String.valueOf(downTimeMailSettings.getBoolean("IS_ENABLED") && serverUpMailSettings.getBoolean("IS_ENABLED"))
            );
         } else if (serverUpMailSettings != null) {
            notificationSettings.put("IS_MAIL_ENABLED", serverUpMailSettings.optString("IS_ENABLED", null));
         } else if (downTimeMailSettings != null) {
            notificationSettings.put("IS_MAIL_ENABLED", downTimeMailSettings.optString("IS_ENABLED", null));
         } else {
            notificationSettings.put("IS_MAIL_ENABLED", "false");
         }

         if (downTimeSMSSettings != null && serverUpSMSSettings != null) {
            notificationSettings.put(
               "IS_SMS_ENABLED", String.valueOf(downTimeSMSSettings.getBoolean("IS_ENABLED") && serverUpSMSSettings.getBoolean("IS_ENABLED"))
            );
         } else if (serverUpSMSSettings != null) {
            notificationSettings.put("IS_SMS_ENABLED", serverUpSMSSettings.optString("IS_ENABLED", null));
         } else if (downTimeSMSSettings != null) {
            notificationSettings.put("IS_SMS_ENABLED", downTimeSMSSettings.optString("IS_ENABLED", null));
         } else {
            notificationSettings.put("IS_SMS_ENABLED", "false");
         }

         String schedulerName = CommonUtil.getProductParamValue("LICENSE_ALARM_SCHEDULER_NAME");
         notificationSettings.put("ENABLE_LICENSE_EXPIRY", SchedulerUtil.getTaskInputAdminStatus(schedulerName) == 3 ? "true" : "false");
         schedulerName = CommonUtil.getProductParamValue("INSTA_NOTIFICATION_SCHEDULER_NAME");
         boolean isScheduleEnabled = SchedulerUtil.getTaskInputAdminStatus(schedulerName) == 3;
         JSONArray allNotifyTypes = InstaNotificationHandler.getAllNotificationTypes();
         JSONObject instantNotifyTypes = new JSONObject();
         JSONObject eventNotifyTypes = new JSONObject();
         boolean isInstantNotifyEnabled = false;
         boolean isEventNotifyEnabled = false;
         boolean isBrowserNotifyEnabled = false;
         JSONObject browserNotifiyTypes = new JSONObject();

         for (int i = 0; i < allNotifyTypes.length(); i++) {
            JSONObject notifyObj = allNotifyTypes.getJSONObject(i);
            if (notifyObj.has("NOTIFICATION_PARENT_NAME")) {
               if (notifyObj.optString("NOTIFICATION_PARENT_NAME").equalsIgnoreCase("Event Notification")) {
                  if (notifyObj.getBoolean("IS_ENABLED")) {
                     isEventNotifyEnabled = true;
                  }

                  eventNotifyTypes.put(notifyObj.optString("ID"), notifyObj.getBoolean("IS_ENABLED"));
               } else if (notifyObj.optString("NOTIFICATION_PARENT_NAME").equalsIgnoreCase("Browser Notification")) {
                  if (notifyObj.getBoolean("IS_ENABLED")) {
                     isBrowserNotifyEnabled = true;
                  }

                  browserNotifiyTypes.put(notifyObj.optString("ID"), notifyObj.getBoolean("IS_ENABLED"));
               } else {
                  if (notifyObj.getBoolean("IS_ENABLED")) {
                     isInstantNotifyEnabled = true;
                  }

                  instantNotifyTypes.put(notifyObj.optString("ID"), notifyObj.getBoolean("IS_ENABLED"));
               }
            }
         }

         notificationSettings.put("EVENT_NOTIFICATION_TYPES", eventNotifyTypes);
         notificationSettings.put("INSTANT_NOTIFICATION_TYPES", instantNotifyTypes);
         notificationSettings.put("BROWSER_NOTIFICATION_TYPES", browserNotifiyTypes);
         notificationSettings.put("EVENT_NOTIFICATION_STATUS", String.valueOf(isScheduleEnabled && isEventNotifyEnabled));
         notificationSettings.put("BROWSER_NOTIFICATION_STATUS", String.valueOf(isBrowserNotifyEnabled));
         notificationSettings.put("INSTANT_NOTIFICATION_STATUS", String.valueOf(isScheduleEnabled && isInstantNotifyEnabled));
         JSONObject notificationTypesStatus = JSONUtil.mergeJSON(eventNotifyTypes, new JSONObject(String.valueOf(instantNotifyTypes)), false);
         JSONUtil.mergeJSON(browserNotifiyTypes, notificationTypesStatus, false);
         notificationSettings.put("INSTA_NOTIFICATION_TYPES_STATUS", notificationTypesStatus);
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return notificationSettings;
   }

   public static void updateNotificationSettings(JSONObject settings) {
      try {
         JSONObject existingSettings = getNotificationSettings();
         String oldDTAlarm = (String)existingSettings.get("IS_MAIL_ENABLED");
         if (!oldDTAlarm.equalsIgnoreCase(settings.optString("IS_MAIL_ENABLED", null))) {
            updateDownTimeAlarm(settings);
         }

         String oldLEAlarm = (String)existingSettings.get("ENABLE_LICENSE_EXPIRY");
         String schedulerName = CommonUtil.getProductParamValue("LICENSE_ALARM_SCHEDULER_NAME");
         if (!oldLEAlarm.equalsIgnoreCase(settings.optString("ENABLE_LICENSE_EXPIRY", null))) {
            SchedulerUtil.setTaskInputAdminStatus(schedulerName, settings.optString("ENABLE_LICENSE_EXPIRY").equalsIgnoreCase("true") ? 3 : 4);
         }

         schedulerName = CommonUtil.getProductParamValue("INSTA_NOTIFICATION_SCHEDULER_NAME");
         JSONObject oldNotifyValues = existingSettings.getJSONObject("INSTA_NOTIFICATION_TYPES_STATUS");
         JSONObject updatedNotifyValues = settings.getJSONObject("INSTA_NOTIFICATION_TYPES_STATUS");
         Iterator<String> it = oldNotifyValues.keys();

         while (it.hasNext()) {
            String notifyId = it.next();
            boolean oldNotifyValue = oldNotifyValues.getBoolean(notifyId);
            boolean updatedNotifyValue = updatedNotifyValues.getBoolean(notifyId);
            if (oldNotifyValue != updatedNotifyValue) {
               InstaNotificationHandler.updateNotificationTypeDetails(updatedNotifyValues);
               break;
            }
         }

         boolean oldState = SchedulerUtil.getTaskInputAdminStatus(schedulerName) == 3;
         boolean currentState = Boolean.valueOf(settings.optString("INSTANT_NOTIFICATION_STATUS", "false"))
            || Boolean.valueOf(settings.optString("EVENT_NOTIFICATION_STATUS", "false"));
         if (oldState != currentState) {
            SchedulerUtil.setTaskInputAdminStatus(schedulerName, currentState ? 3 : 4);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static void updateDownTimeAlarm(JSONObject downTimeAlarmSettings) {
      try {
         boolean enabledownTimeMailAlarm = downTimeAlarmSettings.optString("IS_MAIL_ENABLED").equalsIgnoreCase("true");
         boolean enabledownTimeSMSAlarm = downTimeAlarmSettings.optString("IS_SMS_ENABLED").equalsIgnoreCase("true");
         JSONObject settings = new JSONObject().put("PRODUCT_NAME", CommonUtil.getProductName());
         settings.put("IS_ENABLED", enabledownTimeMailAlarm);
         DownTimeAlarm.updateDownTimeSettings(settings, "MAIL");
         ServerUpTimeAlarm.updateServerUpTimeSettings(settings, "MAIL");
         DownTimeAlarm.setCrashMailConfig("IS_MAIL_ENABLED", downTimeAlarmSettings.optString("IS_MAIL_ENABLED"));
         settings.put("IS_ENABLED", enabledownTimeSMSAlarm);
         DownTimeAlarm.updateDownTimeSettings(settings, "SMS");
         ServerUpTimeAlarm.updateServerUpTimeSettings(settings, "SMS");
         DownTimeAlarm.setCrashMailConfig("IS_SMS_ENABLED", downTimeAlarmSettings.optString("IS_SMS_ENABLED"));
         int enable = new Integer(3);
         long scheduleId = PersistenceUtil.getIDByNameForSchedule("AutomaticDownTimeSchedule");
         if (!enabledownTimeMailAlarm) {
            enable = new Integer(4);
         }

         Criteria c = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Task_Input", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("Task_Input");
            r.set("ADMIN_STATUS", enable);
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static String getMailIdForNotification(String notificationName, boolean ignoreEnabled) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductNotificationSettings", "NOTIFICATION_NAME"), notificationName, 0);
         if (!ignoreEnabled) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADSProductNotificationSettings", "IS_ENABLED"), true, 0));
         }

         DataObject dataObject = CommonUtil.getPersistence().get("ADSProductNotificationSettings", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("ADSProductNotificationSettings");
            if (!(Boolean)row.get("INCLUDE_ALL_ADMINS")) {
               return (String)row.get("MAIL_IDS");
            }

            ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
            if (productData != null) {
               return productData.getAllAdminsMailAddress();
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return null;
   }

   public static boolean setMailIdForNotification(String notificationName, String mailId, boolean includeAdmin, boolean isEnabled) {
      try {
         boolean newrow = false;
         Criteria criteria = new Criteria(Column.getColumn("ADSProductNotificationSettings", "NOTIFICATION_NAME"), notificationName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSProductNotificationSettings", criteria);
         Row r = dataObject.getRow("ADSProductNotificationSettings");
         if (r == null) {
            r = new Row("ADSProductNotificationSettings");
            r.set("NOTIFICATION_NAME", notificationName);
            newrow = true;
         }

         r.set("MAIL_IDS", mailId);
         r.set("INCLUDE_ALL_ADMINS", includeAdmin);
         r.set("IS_ENABLED", isEnabled);
         if (newrow) {
            dataObject.addRow(r);
         } else {
            dataObject.updateRow(r);
         }

         CommonUtil.getPersistence().update(dataObject);
         return true;
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
         return false;
      }
   }
}
