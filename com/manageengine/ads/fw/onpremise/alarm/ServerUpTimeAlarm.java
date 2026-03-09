package com.manageengine.ads.fw.onpremise.alarm;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.onpremise.securityhardening.SecurityHardeningHandler;
import com.manageengine.ads.fw.sms.SMSHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Arrays;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ServerUpTimeAlarm {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject getUpTimeSettings(String productName) {
      return getUpTimeSettings(productName, "MAIL");
   }

   public static JSONObject getUpTimeSettings(String productName, String notificationMode) {
      JSONObject upTimeSettings = null;

      try {
         Persistence per = DBHandler.getPersistenceObject();
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSServerUpTimeAlarmSettings", "NOTIFICATION_MODE"), notificationMode, 0));
         DataObject obj = per.get(Arrays.asList("ADSServerUpTimeAlarmSettings", "ADSProducts"), c);
         if (obj.containsTable("ADSServerUpTimeAlarmSettings")) {
            upTimeSettings = new JSONObject();
            Row row = obj.getFirstRow("ADSServerUpTimeAlarmSettings");

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  upTimeSettings.put(col, row.get(col));
               }
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }

      return upTimeSettings;
   }

   public static void updateServerUpTimeSettings(JSONObject upTimeSettings) {
      updateServerUpTimeSettings(upTimeSettings, "MAIL");
   }

   public static void updateServerUpTimeSettings(JSONObject upTimeSettings, String notificationMode) {
      try {
         String productName = upTimeSettings.optString("PRODUCT_NAME", null);
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSServerUpTimeAlarmSettings", "NOTIFICATION_MODE"), notificationMode, 0));
         DataObject dO = DBHandler.getPersistenceObject().get("ADSServerUpTimeAlarmSettings", c);
         Row row = dO.isEmpty() ? new Row("ADSServerUpTimeAlarmSettings") : dO.getRow("ADSServerUpTimeAlarmSettings");

         for (String col : row.getColumns()) {
            if (upTimeSettings.has(col)) {
               row.set(col, MetaDataUtil.convert(upTimeSettings.optString(col, null), row.getColumnType(col)));
            }
         }

         row.set("NOTIFICATION_MODE", notificationMode);
         if (dO.isEmpty()) {
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         DBHandler.getPersistenceObject().update(dO);
      } catch (Exception var9) {
         out.log(Level.INFO, " ", (Throwable)var9);
      }
   }

   public static void triggerMail() {
      String toAddress = null;
      String selfProductName = CommonUtil.getProductName();

      try {
         JSONObject upTimeSettings = getUpTimeSettings(selfProductName, "MAIL");
         if (upTimeSettings == null || !upTimeSettings.optBoolean("IS_ENABLED")) {
            out.log(Level.INFO, "UpTime Notifications not configured hence returning..");
            return;
         }

         upTimeSettings.put("ADD_SECURITY_ALERT_BANNER", SecurityHardeningHandler.getSecurityHardeningParams().optBoolean("IS_SERVERUP_MAIL_BANNER_ENABLED"));
         JSONObject settings = AlarmHandler.getMailSettings(upTimeSettings, false);
         if (settings != null) {
            MailAction.sendMail(settings);
         } else {
            Date date = new Date();
            out.log(Level.INFO, "Product is UP on " + date.toString());
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public static void triggerSMS() {
      String selfProductName = CommonUtil.getProductName();

      try {
         JSONObject upTimeSettings = getUpTimeSettings(selfProductName, "SMS");
         if (upTimeSettings != null && upTimeSettings.optBoolean("IS_ENABLED")) {
            JSONObject smsSettings = AlarmHandler.getSMSSettings(upTimeSettings);
            if (smsSettings != null) {
               SMSHandler.sendSMS(smsSettings.optString("MOBILE_NUMBER"), smsSettings.optString("MESSAGE"));
            } else {
               Date date = new Date();
               out.log(Level.INFO, "Product is UP on " + date.toString());
            }
         } else {
            out.log(Level.INFO, "UpTime Notifications not configured hence returning..");
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }
   }
}
