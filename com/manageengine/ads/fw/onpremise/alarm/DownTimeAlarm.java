package com.manageengine.ads.fw.onpremise.alarm;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.mail.MailInterface;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import com.manageengine.ads.fw.onpremise.securityhardening.SecurityHardeningHandler;
import com.manageengine.ads.fw.security.SecretHandler;
import com.manageengine.ads.fw.security.SecurityCipher;
import com.manageengine.ads.fw.sms.SMSHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DownTimeAlarm {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static String configFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "DownTimeAlert.properties";
   private static SecurityCipher encryptor;
   private static String downtimeNotifierSecretKey;

   public static JSONObject getDownTimeSettings(String productName) {
      return getDownTimeSettings(productName, "MAIL");
   }

   public static JSONObject getDownTimeSettings(String productName, String notificationMode) {
      JSONObject downTimeSettings = null;

      try {
         Persistence per = DBHandler.getPersistenceObject();
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSDownTimeSettings", "NOTIFICATION_MODE"), notificationMode, 0));
         DataObject obj = per.get(Arrays.asList("ADSDownTimeSettings", "ADSProducts"), c);
         if (obj.containsTable("ADSDownTimeSettings")) {
            downTimeSettings = new JSONObject();
            Row row = obj.getFirstRow("ADSDownTimeSettings");

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  downTimeSettings.put(col, row.get(col));
               }
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }

      return downTimeSettings;
   }

   public static void updateDownTimeSettings(JSONObject downTimeSettings) {
      updateDownTimeSettings(downTimeSettings, "MAIL");
   }

   public static void updateDownTimeSettings(JSONObject downTimeSettings, String notificationMode) {
      try {
         String productName = downTimeSettings.optString("PRODUCT_NAME", null);
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSDownTimeSettings", "NOTIFICATION_MODE"), notificationMode, 0));
         DataObject dO = DBHandler.getPersistenceObject().get("ADSDownTimeSettings", c);
         Row row = dO.isEmpty() ? new Row("ADSDownTimeSettings") : dO.getRow("ADSDownTimeSettings");

         for (String col : row.getColumns()) {
            if (downTimeSettings.has(col)) {
               row.set(col, MetaDataUtil.convert(downTimeSettings.optString(col, null), row.getColumnType(col)));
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
         JSONObject downTimeSettings = getDownTimeSettings(selfProductName, "MAIL");
         if (downTimeSettings == null || !downTimeSettings.getBoolean("IS_ENABLED")) {
            out.log(Level.INFO, "DownTime Notifications not configured hence returning..");
            return;
         }

         downTimeSettings.put("ADD_SECURITY_ALERT_BANNER", SecurityHardeningHandler.getSecurityHardeningParams().optBoolean("IS_DOWNTIME_MAIL_BANNER_ENABLED"));
         JSONObject settings = AlarmHandler.getMailSettings(downTimeSettings, true);
         if (settings != null) {
            MailAction.sendMail(settings);
         } else {
            Date date = new Date();
            out.log(Level.INFO, "Accidently shutdown on " + date.toString());
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public static void triggerSMS() {
      String selfProductName = CommonUtil.getProductName();

      try {
         JSONObject downTimeSettings = getDownTimeSettings(selfProductName, "SMS");
         if (downTimeSettings != null && downTimeSettings.getBoolean("IS_ENABLED")) {
            JSONObject smsSettings = AlarmHandler.getSMSSettings(downTimeSettings);
            if (smsSettings != null) {
               SMSHandler.sendSMS(smsSettings.optString("MOBILE_NUMBER"), smsSettings.optString("MESSAGE"));
            } else {
               Date date = new Date();
               out.log(Level.INFO, "Accidently shutdown on " + date.toString());
            }
         } else {
            out.log(Level.INFO, "DownTime SMS Notifications not configured hence returning..");
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   public static void notifyDowntime(String parentProduct, Boolean status) {
      try {
         String notificationName = "PRODUCT_DOWN_NOTIFIER";
         JSONObject obj = new JSONObject();
         JSONObject statusObj = new JSONObject();
         statusObj.put("PRODUCT_ID", Long.toString(CommonUtil.getProductId()));
         statusObj.put("DOWN_STATUS", Boolean.toString(status));
         obj.put("NOTIFICATION_NAME", notificationName);
         obj.put("PRODUCT_STATUS", new JSONArray().put(statusObj));
         NotificationHandler.remoteNotification(CommonUtil.getProductId(parentProduct), notificationName, obj.toString());
      } catch (Exception var5) {
         out.log(Level.INFO, "Notification not sent to Parent product : " + var5.getMessage());
      }
   }

   public static void storeConfig() {
      OutputStream file = null;

      try {
         file = new FileOutputStream(configFile);
         Properties prop = new Properties();
         encryptor = ADSObjectBuilder.getInstance().getEncryptionProvider();
         downtimeNotifierSecretKey = SecretHandler.getSecret("DOWNTIME_NOTIFY_ENCRYPT_DECRYPT");
         prop.setProperty("ENCRYPTOR_CLASS", encryptor.getClass().getName());
         prop.setProperty("DOWNTIME_NOTIFY_ENCRYPT_DECRYPT", downtimeNotifierSecretKey);
         JSONObject downTimeMailSettings = getDownTimeSettings(CommonUtil.getProductName(), "MAIL");
         JSONObject downTimeSMSSettings = getDownTimeSettings(CommonUtil.getProductName(), "SMS");
         if (downTimeMailSettings != null) {
            prop.setProperty("IS_MAIL_ENABLED", encryptor.encrypt(downTimeMailSettings.optString("IS_ENABLED"), downtimeNotifierSecretKey));
            JSONObject mailSettings = null;
            if (MailHandler.isMailConfigured()) {
               mailSettings = MailHandler.getMailSettings();
               if (mailSettings.optBoolean("IS_MODERN_SMTP_AUTH")) {
                  Token tokens = OAuthUtil.getTokenUsingCredentialId(mailSettings.getLong("AUTH_CREDENTIAL_ID"));
                  mailSettings.put("TOKENS", new JSONObject(tokens));
                  mailSettings.put("PROXY_SETTING", ProxyHandler.getProxySettings());
                  mailSettings.put("PERSIST_TOKEN", false);
               }

               prop.setProperty("MAIL_SETTINGS", encryptor.encrypt(mailSettings.toString(), downtimeNotifierSecretKey));
               JSONObject crashAlarmSettings = new JSONObject();
               crashAlarmSettings.put("SUBJECT", downTimeMailSettings.optString("CRASH_SUBJECT"));
               crashAlarmSettings.put("CONTENT", downTimeMailSettings.optString("CRASH_CONTENT"));
               JSONObject crashMailContent = AlarmHandler.getMailSettings(crashAlarmSettings, true);
               prop.setProperty("CRASH_MAIL_CONTENT", encryptor.encrypt(crashMailContent.toString(), downtimeNotifierSecretKey));
            }

            MailInterface mailHandler = MailHandler.getMailInterfaceFromSettings(mailSettings);
            String mailHandlerClassName = mailHandler.getClass().getName();
            prop.setProperty("MAIL_HANDLER", encryptor.encrypt(mailHandlerClassName, downtimeNotifierSecretKey));
            prop.setProperty("IS_MAIL_SENT", encryptor.encrypt("false", downtimeNotifierSecretKey));
         }

         if (downTimeSMSSettings != null) {
            JSONObject crashAlarmSettings = new JSONObject();
            crashAlarmSettings.put("CONTENT", downTimeSMSSettings.optString("CRASH_CONTENT"));
            JSONObject smsSettings = AlarmHandler.getSMSSettings(crashAlarmSettings);
            prop.setProperty("IS_SMS_ENABLED", encryptor.encrypt(downTimeSMSSettings.optString("IS_ENABLED"), downtimeNotifierSecretKey));
            prop.setProperty("SMS_SETTINGS", encryptor.encrypt(smsSettings.toString(), downtimeNotifierSecretKey));
            if (smsSettings != null) {
               prop.setProperty("MOBILE_NO", encryptor.encrypt(smsSettings.optString("MOBILE_NUMBER"), downtimeNotifierSecretKey));
               prop.setProperty("IS_SMS_SENT", encryptor.encrypt("false", downtimeNotifierSecretKey));
            }
         }

         prop.store(file, null);
         out.log(Level.INFO, "DownTimeAlarm initialised");
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception in instantiating class: DownTimeAlarm " + var10.getMessage());
      } finally {
         CommonUtil.closeSilently(file);
      }
   }

   public static void setCrashMailConfig(String key, String value) {
      OutputStream file = null;

      try {
         Properties props = CommonUtil.getProperties(configFile);
         encryptor = (SecurityCipher)Class.forName(props.getProperty("ENCRYPTOR_CLASS")).newInstance();
         downtimeNotifierSecretKey = SecretHandler.getSecret("DOWNTIME_NOTIFY_ENCRYPT_DECRYPT");
         if (downtimeNotifierSecretKey == null) {
            downtimeNotifierSecretKey = props.getProperty("DOWNTIME_NOTIFY_ENCRYPT_DECRYPT");
         }

         props.setProperty(key, encryptor.encrypt(value, downtimeNotifierSecretKey));
         file = new FileOutputStream(configFile);
         props.store(file, null);
      } catch (Exception var7) {
         out.log(Level.INFO, " " + var7.getMessage());
      } finally {
         CommonUtil.closeSilently(file);
      }
   }

   public static void notifyCrash() {
      try {
         Properties props = CommonUtil.getProperties(configFile);
         encryptor = (SecurityCipher)Class.forName(props.getProperty("ENCRYPTOR_CLASS")).newInstance();
         downtimeNotifierSecretKey = props.getProperty("DOWNTIME_NOTIFY_ENCRYPT_DECRYPT");
         boolean skipDownTimeAlarm = props.getProperty("SKIP_DOWNTIME") != null
            ? Boolean.parseBoolean(encryptor.decrypt(props.getProperty("SKIP_DOWNTIME"), downtimeNotifierSecretKey))
            : false;
         boolean isMailSent = props.getProperty("IS_MAIL_SENT") != null
            ? Boolean.parseBoolean(encryptor.decrypt(props.getProperty("IS_MAIL_SENT"), downtimeNotifierSecretKey))
            : true;
         boolean isSMSSent = props.getProperty("IS_SMS_SENT") != null
            ? Boolean.parseBoolean(encryptor.decrypt(props.getProperty("IS_SMS_SENT"), downtimeNotifierSecretKey))
            : true;
         boolean isMailEnabled = props.getProperty("IS_MAIL_ENABLED") != null
            ? Boolean.parseBoolean(encryptor.decrypt(props.getProperty("IS_MAIL_ENABLED"), downtimeNotifierSecretKey))
            : false;
         boolean isSMSEnabled = props.getProperty("IS_SMS_ENABLED") != null
            ? Boolean.parseBoolean(encryptor.decrypt(props.getProperty("IS_SMS_ENABLED"), downtimeNotifierSecretKey))
            : false;
         JSONObject mailSettings = new JSONObject(encryptor.decrypt(props.getProperty("MAIL_SETTINGS"), downtimeNotifierSecretKey));
         if (!skipDownTimeAlarm && !isMailSent && isMailEnabled && props.getProperty("MAIL_SETTINGS") != null) {
            String mailHandlerClass = encryptor.decrypt(props.getProperty("MAIL_HANDLER"), downtimeNotifierSecretKey);
            JSONObject mailContent = new JSONObject(encryptor.decrypt(props.getProperty("CRASH_MAIL_CONTENT"), downtimeNotifierSecretKey));
            MailInterface mailHandler = (MailInterface)Class.forName(mailHandlerClass).newInstance();
            mailHandler.sendMail(mailContent, mailSettings, null);
            setCrashMailConfig("IS_MAIL_SENT", "true");
            out.log(Level.INFO, "Crash Mail Sent");
         }

         if (!skipDownTimeAlarm && !isSMSSent && isSMSEnabled && props.getProperty("SMS_SETTINGS") != null) {
            JSONObject smsSettings = new JSONObject(encryptor.decrypt(props.getProperty("SMS_SETTINGS"), downtimeNotifierSecretKey));
            String adminMobileNo = smsSettings.optString("MOBILE_NUMBER");
            Class classToInvoke = Class.forName(smsSettings.optString("CLASS_TO_INVOKE"));
            Properties providerProps = JSONUtil.getProperties(smsSettings.optJSONObject("PROVIDER_PROPS", new JSONObject()));
            if (classToInvoke != null && adminMobileNo != null && !adminMobileNo.isEmpty()) {
               Properties msgProps = new Properties();
               msgProps.put("NUMBERS", new String[]{adminMobileNo});
               msgProps.put("MESSAGE", smsSettings.optString("MESSAGE"));
               msgProps.put("MAIL_SERVER", mailSettings);
               msgProps.put("IS_DOWNTIME_SMS", true);
               SMSHandler.sendSMS(classToInvoke, providerProps, msgProps);
               setCrashMailConfig("IS_SMS_SENT", "true");
               out.log(Level.INFO, "Crash SMS Sent");
            }
         } else {
            out.log(Level.INFO, "DownTime Notifications not configured hence returning..");
         }
      } catch (Exception var12) {
         out.log(Level.INFO, " ", (Throwable)var12);
      }
   }

   public static void main(String[] args) {
      try {
         notifyCrash();
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
      }
   }
}
