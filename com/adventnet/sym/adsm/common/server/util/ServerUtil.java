package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.scheduler.SchedulerUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.alarm.DownTimeAlarm;
import com.manageengine.ads.fw.instanotification.InstaNotificationHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.license.alarm.LicenseUsageHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.JSONUtil;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONObject;

public class ServerUtil {
   public static final String[] MAIL_PARAMS = new String[]{
      "MAIL_SERVER",
      "SMTP_PORT",
      "FROM_ADDRESS",
      "MAIL_SERVER_USER",
      "MAIL_SERVER_PWD",
      "USE_SECURE_CONNECTION",
      "HTML_FORMAT",
      "ADMIN_MAIL_ID",
      "NOTIFY_LICENSE_EXPIRY",
      "NOTIFY_DOWN_TIME",
      "NOTIFY_SECONDARY",
      "NOTIFY_LIC_EXPIRY_DAYS",
      "NOTIFY_UNUSED_LICENSE_LIMIT",
      "INSTA_NOTIFICATION_TYPES_STATUS",
      "EVENT_NOTIFICATION_TYPES",
      "EVENT_NOTIFICATION_STATUS",
      "INSTANT_NOTIFICATION_TYPES",
      "INSTANT_NOTIFICATION_STATUS"
   };
   public static final String[] ADS_MAIL_PARAMS = new String[]{
      "SERVER_NAME", "PORT", "FROM_MAIL_ID", "USER_NAME", "PASSWORD", "CONNECTION_SECURITY_ID", "ENABLE_HTML_FORMAT", "ADMIN_MAIL_ID"
   };
   public static final String[] ADS_ADDITIONAL_MODERN_MAIL_PARAMS = new String[]{
      "TOKENS", "AUTH_CREDENTIAL_ID", "ADDITIONAL_PARAMS", "CREDENTIAL", "ENVIRONMENT", "PROXY_SETTING", "PERSIST_TOKEN"
   };
   public static final String[] PROXY_PARAMS = new String[]{"SERVER_NAME", "PORT", "USER_NAME", "PASSWORD"};
   public static final String[] PROXY_PROPS = new String[]{"https.proxyHost", "https.proxyPort", "https.proxyUser", "https.proxyPassword"};
   private static final String SMPP_ADDRESS_TON = "[{\"0\":\"Unknown\"},{\"1\":\"International\"},{\"2\":\"National\"},{\"3\":\"Network Specific\"},{\"4\":\"Subscriber Number\"},{\"5\":\"Alphanumeric\"},{\"6\":\"Abbreviated\"}]";
   private static final String SMPP_ADDRESS_NPI = "[{\"0\":\"Unknown\"},{\"1\":\"ISDN\"},{\"3\":\"Data\"},{\"4\":\"Telex\"},{\"6\":\"Land Mobile\"},{\"8\":\"National\"},{\"9\":\"Private\"},{\"10\":\"ERMES\"},{\"14\":\"Internet (IP)\"},{\"18\":\"WAP Client Id \"}]";
   public static final String SUPPORTED_TIME_OUT = "[{\"5\":\"5\"},{\"10\":\"10\"},{\"15\":\"15\"},{\"20\":\"20\"},{\"25\":\"25\"},{\"30\":\"30\"}]";
   public static final String SUPPORTED_BIND_TYPE = "[{\"2\":\"Bind Transmitter\"},{\"9\":\"Bind Transceiver\"}]";

   public static Properties getMailServerSettings() {
      Properties prop = new Properties();

      try {
         JSONObject adsMailProp = MailHandler.getMailSettings();
         JSONObject adsConnSecurity = MailHandler.getConnectionSecurity();
         if (adsMailProp.has("SERVER_NAME") && adsMailProp.get("SERVER_NAME") != null) {
            for (int i = 0; i < ADS_MAIL_PARAMS.length; i++) {
               String key = MAIL_PARAMS[i];
               if (!adsMailProp.has(ADS_MAIL_PARAMS[i]) || adsMailProp.get(ADS_MAIL_PARAMS[i]) == null) {
                  prop.put(key, "");
               } else if ("CONNECTION_SECURITY_ID".equals(ADS_MAIL_PARAMS[i]) && adsConnSecurity.has(adsMailProp.get(ADS_MAIL_PARAMS[i]).toString())) {
                  prop.put(key, adsConnSecurity.get(adsMailProp.get(ADS_MAIL_PARAMS[i]).toString()));
               } else {
                  prop.put(key, adsMailProp.get(ADS_MAIL_PARAMS[i]));
               }
            }
         } else {
            String mailServer = "";
            DataObject o = CommonUtil.getPersistence().get("ADSMExchangeServers", (Criteria)null);
            if (!o.isEmpty()) {
               Row r = o.getFirstRow("ADSMExchangeServers");
               mailServer = (String)r.get("SERVER_NAME");
               if (mailServer.indexOf("/") > 0) {
                  mailServer = mailServer.substring(mailServer.lastIndexOf("/") + 1);
               }
            }

            String[] ar = new String[]{mailServer, "25", "noreply@adselfserviceplus.com", "", "", "", "", "", "", "", "", "", "", "", "", "", "", ""};

            for (int ix = 0; ix < MAIL_PARAMS.length - 1; ix++) {
               String key = MAIL_PARAMS[ix];
               prop.put(key, ar[ix]);
            }
         }

         String adminMailId = "";
         if (adsMailProp.has("ADMIN_MAIL_ID") && adsMailProp.optString("ADMIN_MAIL_ID", null) != null) {
            adminMailId = adsMailProp.get("ADMIN_MAIL_ID") != null ? (String)adsMailProp.get("ADMIN_MAIL_ID") : "";
         }

         boolean htmlFormat = false;
         if (adsMailProp.has("ENABLE_HTML_FORMAT")) {
            htmlFormat = (Boolean)adsMailProp.get("ENABLE_HTML_FORMAT");
         }

         boolean isModernSmtpAuth = false;
         if (adsMailProp.has("IS_MODERN_SMTP_AUTH")) {
            isModernSmtpAuth = (Boolean)adsMailProp.get("IS_MODERN_SMTP_AUTH");
            if (isModernSmtpAuth) {
               for (String key : ADS_ADDITIONAL_MODERN_MAIL_PARAMS) {
                  if (adsMailProp.has(key)) {
                     prop.put(key, adsMailProp.get(key));
                  }
               }
            }
         }

         prop.put("HTML_FORMAT", htmlFormat ? "true" : "false");
         prop.put("IS_MODERN_SMTP_AUTH", isModernSmtpAuth);
         prop.put("ADMIN_MAIL_ID", adminMailId);
         prop.put("NOTIFY_LICENSE_EXPIRY", SchedulerUtil.getTaskInputAdminStatus("LicenseExpirySchedule") == 3 ? "true" : "false");
         getInstaNotificationSettings(prop);
         prop.put("NOTIFY_LIC_EXPIRY_DAYS", getNotifyDaysJSON());
         JSONObject usageCount = LicenseUsageHandler.getUsageCount("DomainUsers");
         JSONArray notifyUnusedLicLimit = usageCount != null && usageCount.has("DomainUsers") ? usageCount.getJSONArray("DomainUsers") : new JSONArray("[-1]");
         prop.put("NOTIFY_UNUSED_LICENSE_LIMIT", notifyUnusedLicLimit);
         prop.put("NOTIFY_DOWN_TIME", getDownTimeAlarmStatus() ? "true" : "false");
         String notifySecondary = ADSMPersUtil.getSyMParameter("NOTIFY_SECONDARY") != null ? ADSMPersUtil.getSyMParameter("NOTIFY_SECONDARY") : "false";
         prop.put("NOTIFY_SECONDARY", notifySecondary);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return prop;
   }

   public static void getInstaNotificationSettings(Properties prop) {
      try {
         JSONArray allNotifyTypes = InstaNotificationHandler.getAllNotificationTypes();
         JSONObject instantNotifyTypes = new JSONObject();
         JSONObject eventNotifyTypes = new JSONObject();
         boolean isInstantNotifyEnabled = false;
         boolean isEventNotifyEnabled = false;

         for (int i = 0; i < allNotifyTypes.length(); i++) {
            JSONObject notifyObj = allNotifyTypes.getJSONObject(i);
            if (notifyObj.has("NOTIFICATION_PARENT_NAME")) {
               if (notifyObj.optString("NOTIFICATION_PARENT_NAME", null).equalsIgnoreCase("Event Notification")) {
                  if (notifyObj.getBoolean("IS_ENABLED")) {
                     isEventNotifyEnabled = true;
                  }

                  eventNotifyTypes.put(notifyObj.optString("ID", null), notifyObj.getBoolean("IS_ENABLED"));
               } else {
                  if (notifyObj.getBoolean("IS_ENABLED")) {
                     isInstantNotifyEnabled = true;
                  }

                  instantNotifyTypes.put(notifyObj.optString("ID", null), notifyObj.getBoolean("IS_ENABLED"));
               }
            }
         }

         String schedulerName = com.manageengine.ads.fw.util.CommonUtil.getProductParamValue("INSTA_NOTIFICATION_SCHEDULER_NAME");
         boolean isScheduleEnabled = SchedulerUtil.getTaskInputAdminStatus(schedulerName) == 3;
         prop.put("EVENT_NOTIFICATION_TYPES", eventNotifyTypes);
         prop.put("INSTANT_NOTIFICATION_TYPES", instantNotifyTypes);
         prop.put("EVENT_NOTIFICATION_STATUS", isScheduleEnabled && isEventNotifyEnabled);
         prop.put("INSTANT_NOTIFICATION_STATUS", isScheduleEnabled && isInstantNotifyEnabled);
         prop.put("INSTA_NOTIFICATION_TYPES_STATUS", JSONUtil.mergeJSON(eventNotifyTypes, new JSONObject(String.valueOf(instantNotifyTypes)), false));
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static boolean setMailServerSettings(Properties prop) {
      JSONObject adsMailProp = new JSONObject();
      boolean updated = false;

      try {
         SendMailAPI.getInstance().stopSMTPConnection();
         boolean toBeUpdate = false;
         Properties p = getMailServerSettings();

         for (String key : MAIL_PARAMS) {
            String formProp = (String)prop.get(key);
            if (formProp != null && !formProp.equalsIgnoreCase(String.valueOf(p.get(key)))) {
               toBeUpdate = true;
               break;
            }
         }

         if (toBeUpdate) {
            JSONObject adsConnSecurity = MailHandler.getConnectionSecurity();

            for (int i = 0; i < ADS_MAIL_PARAMS.length; i++) {
               String keyx = ADS_MAIL_PARAMS[i];
               if (prop.get(MAIL_PARAMS[i]) == null) {
                  adsMailProp.put(keyx, "");
               } else if (!"USE_SECURE_CONNECTION".equals(MAIL_PARAMS[i])) {
                  adsMailProp.put(keyx, prop.get(MAIL_PARAMS[i]));
               } else {
                  Iterator objIterator = adsConnSecurity.keys();

                  while (objIterator.hasNext()) {
                     String secId = (String)objIterator.next();
                     if (adsConnSecurity.optString(secId, null).equalsIgnoreCase(prop.get(MAIL_PARAMS[i]).toString())) {
                        adsMailProp.put(keyx, secId);
                        break;
                     }
                  }

                  if (!adsMailProp.has("CONNECTION_SECURITY_ID")) {
                     adsMailProp.put("CONNECTION_SECURITY_ID", "");
                  }
               }
            }

            adsMailProp.put("ENABLE_HTML_FORMAT", prop.getProperty("HTML_FORMAT").equals("true"));
            MailHandler.setMailSettings(adsMailProp, new boolean[0]);
            SchedulerUtil.setTaskInputAdminStatus("LicenseExpirySchedule", prop.getProperty("NOTIFY_LICENSE_EXPIRY").equals("true") ? 3 : 4);
            JSONObject oldNotifyValues = (JSONObject)p.get("INSTA_NOTIFICATION_TYPES_STATUS");
            JSONObject updatedNotifyValues = new JSONObject(prop.getProperty("INSTA_NOTIFICATION_TYPES_STATUS"));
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

            String schedulerName = com.manageengine.ads.fw.util.CommonUtil.getProductParamValue("INSTA_NOTIFICATION_SCHEDULER_NAME");
            boolean oldState = SchedulerUtil.getTaskInputAdminStatus(schedulerName) == 3;
            boolean currentState = Boolean.valueOf(prop.getProperty("INSTANT_NOTIFICATION_STATUS"))
               || Boolean.valueOf(prop.getProperty("EVENT_NOTIFICATION_STATUS"));
            if (oldState != currentState) {
               SchedulerUtil.setTaskInputAdminStatus(schedulerName, currentState ? 3 : 4);
            }

            updateDownTimeAlarm(prop.getProperty("NOTIFY_DOWN_TIME").equals("true"), "MAIL");
            if (prop.getProperty("NOTIFY_LICENSE_EXPIRY").equals("true")) {
               if (prop.getProperty("NOTIFY_LIC_EXPIRY_DAYS") != null) {
                  JSONArray Json = new JSONArray("[" + prop.getProperty("NOTIFY_LIC_EXPIRY_DAYS") + "]");
                  LicenseManager.setLicenseExpiryDays(Json);
               }

               if (prop.getProperty("NOTIFY_UNUSED_LICENSE_LIMIT") != null && !prop.getProperty("NOTIFY_UNUSED_LICENSE_LIMIT").equals("")) {
                  JSONArray usageCount = new JSONArray("[" + prop.getProperty("NOTIFY_UNUSED_LICENSE_LIMIT").trim() + "]");
                  JSONObject usageJson = new JSONObject();
                  usageJson.put("DomainUsers", usageCount);
                  LicenseUsageHandler.setUsageCount(usageJson);
               }
            } else {
               LicenseUsageHandler.setUsageCount(new JSONObject("{\"DomainUsers\":[-1]}"));
            }

            ADSMPersUtil.updateSyMParameter("NOTIFY_SECONDARY", prop.getProperty("NOTIFY_SECONDARY"));
            com.manageengine.ads.fw.util.CommonUtil.setProductParamValue(
               com.manageengine.ads.fw.util.CommonUtil.getProductId().toString(), "NOTIFY_SECONDARY", prop.getProperty("NOTIFY_SECONDARY")
            );
            updated = true;
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return updated;
   }

   public static JSONObject getSMSSettings() {
      JSONObject smsSettings = new JSONObject();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSSMSProvider", (Criteria)null);
         if (!obj.isEmpty()) {
            JSONArray providers = new JSONArray();
            Iterator providerIt = obj.getRows("ADSSMSProvider");

            while (providerIt.hasNext()) {
               Row providerRow = (Row)providerIt.next();
               Long providerId = (Long)providerRow.get("PROVIDER_ID");
               JSONObject provider = new JSONObject();

               for (Object object : providerRow.getColumns()) {
                  String cN = (String)object;
                  Object rowValue = providerRow.get(cN);
                  provider.put(cN, rowValue != null ? rowValue : "");
               }

               providers.put(provider);
               Criteria accCri = new Criteria(Column.getColumn("ADSSMSServerConfig", "PROVIDER_ID"), providerId, 0);
               accCri = accCri.and(new Criteria(Column.getColumn("ADSSMSServerConfig", "IS_SELECTED"), true, 0));
               DataObject accDO = CommonUtil.getPersistence().get("ADSSMSServerConfig", accCri);
               if (!accDO.isEmpty()) {
                  JSONObject smsAccount = new JSONObject();
                  Row accRow = accDO.getRow("ADSSMSServerConfig");

                  for (Object object : accRow.getColumns()) {
                     String cN = (String)object;
                     Object rowValue = accRow.get(cN);
                     smsAccount.put(cN, rowValue != null ? rowValue : "");
                  }

                  smsSettings.put("SMS_ACCOUNT", smsAccount);
                  JSONArray apiSettings = getSMSAPISettings(providerId);
                  if (apiSettings.length() != 0) {
                     smsSettings.put("API_SETTINGS", apiSettings);
                  }

                  smsSettings.put("SELECTED_PROVIDER", (String)providerRow.get("PROVIDER_NAME"));
               }
            }

            smsSettings.put("PROVIDERS", providers);
            smsSettings.put("CUSTOM_SMS_TYPE", new JSONArray("['HTTP', 'SMTP','SMPP']"));
            smsSettings.put(
               "ADDRESS_TON",
               new JSONArray(
                  "[{\"0\":\"Unknown\"},{\"1\":\"International\"},{\"2\":\"National\"},{\"3\":\"Network Specific\"},{\"4\":\"Subscriber Number\"},{\"5\":\"Alphanumeric\"},{\"6\":\"Abbreviated\"}]"
               )
            );
            smsSettings.put(
               "ADDRESS_NPI",
               new JSONArray(
                  "[{\"0\":\"Unknown\"},{\"1\":\"ISDN\"},{\"3\":\"Data\"},{\"4\":\"Telex\"},{\"6\":\"Land Mobile\"},{\"8\":\"National\"},{\"9\":\"Private\"},{\"10\":\"ERMES\"},{\"14\":\"Internet (IP)\"},{\"18\":\"WAP Client Id \"}]"
               )
            );
            smsSettings.put(
               "SUPPORTED_TIME_OUT", new JSONArray("[{\"5\":\"5\"},{\"10\":\"10\"},{\"15\":\"15\"},{\"20\":\"20\"},{\"25\":\"25\"},{\"30\":\"30\"}]")
            );
            smsSettings.put("SUPPORTED_BIND_TYPE", new JSONArray("[{\"2\":\"Bind Transmitter\"},{\"9\":\"Bind Transceiver\"}]"));
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return smsSettings;
   }

   public static JSONArray getSMSAPISettings(Long providerId) {
      JSONArray apiSettings = new JSONArray();

      try {
         Criteria apiCri = new Criteria(Column.getColumn("ADSSMSAPISettings", "PROVIDER_ID"), providerId, 0);
         DataObject apiDO = CommonUtil.getPersistence().get("ADSSMSAPISettings", apiCri);
         if (!apiDO.isEmpty()) {
            Iterator apiIt = apiDO.getRows("ADSSMSAPISettings");

            while (apiIt.hasNext()) {
               JSONObject settings = new JSONObject();
               Row apiRows = (Row)apiIt.next();

               for (Object object : apiRows.getColumns()) {
                  String cN = (String)object;
                  Object rowValue = apiRows.get(cN);
                  settings.put(cN, rowValue != null ? rowValue : "");
               }

               apiSettings.put(settings);
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return apiSettings;
   }

   public static void setSMSSettings(JSONObject smsSettings) {
      try {
         Long providerId = smsSettings.getLong("PROVIDER_ID");
         if (!smsSettings.isNull("API_SETTINGS")) {
            JSONArray jsonArr = smsSettings.getJSONArray("API_SETTINGS");
            JSONObject jsonObj = jsonArr.getJSONObject(0);
            if (!jsonObj.isNull("API_TYPE")) {
               String apiType = jsonObj.optString("API_TYPE", null);
               Criteria c = new Criteria(Column.getColumn("ADSSMSAPISettings", "PROVIDER_ID"), providerId, 0);
               c = c.and(new Criteria(Column.getColumn("ADSSMSAPISettings", "API_TYPE"), apiType, 0));
               DataObject obj = CommonUtil.getPersistence().get("ADSSMSAPISettings", c);
               Row r = !obj.isEmpty() ? obj.getRow("ADSSMSAPISettings") : new Row("ADSSMSAPISettings");
               Iterator keys = jsonObj.keys();

               while (keys.hasNext()) {
                  String key = (String)keys.next();
                  r.set(key, jsonObj.get(key));
               }

               if (!obj.isEmpty()) {
                  obj.updateRow(r);
                  CommonUtil.getPersistence().update(obj);
               } else {
                  obj.addRow(r);
                  CommonUtil.getPersistence().add(obj);
               }
            }
         }

         if (!smsSettings.isNull("SMS_ACCOUNT")) {
            DataObject obj = null;
            JSONObject jsonObj = smsSettings.getJSONObject("SMS_ACCOUNT");
            if (!jsonObj.isNull("IS_SELECTED")) {
               obj = CommonUtil.getPersistence().get("ADSSMSServerConfig", (Criteria)null);
               if (!obj.isEmpty()) {
                  Iterator rows = obj.getRows("ADSSMSServerConfig");

                  while (rows.hasNext()) {
                     Row r = (Row)rows.next();
                     r.set("IS_SELECTED", false);
                     obj.updateRow(r);
                  }

                  CommonUtil.getPersistenceLite().update(obj);
               }
            }

            Criteria c = new Criteria(Column.getColumn("ADSSMSServerConfig", "PROVIDER_ID"), providerId, 0);
            obj = CommonUtil.getPersistence().get("ADSSMSServerConfig", c);
            Row r = !obj.isEmpty() ? obj.getRow("ADSSMSServerConfig") : new Row("ADSSMSServerConfig");
            Iterator keys = jsonObj.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               if (!jsonObj.get(key).equals("")) {
                  r.set(key, jsonObj.get(key));
               }
            }

            if (!obj.isEmpty()) {
               obj.updateRow(r);
               CommonUtil.getPersistence().update(obj);
            } else {
               r.set("NO_OF_SMS_SENT", "0");
               obj.addRow(r);
               CommonUtil.getPersistence().add(obj);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static boolean isSMSAddonConfigured() {
      try {
         ArrayList smsTables = new ArrayList();
         smsTables.add("ADSSMSProvider");
         smsTables.add("ADSSMSAPISettings");
         Criteria crit = new Criteria(Column.getColumn("ADSSMSProvider", "PROVIDER_NAME"), "Clickatell", 0, false);
         DataObject obj = CommonUtil.getPersistence().get(smsTables, crit);
         if (!obj.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static Long getSMSSentCount(String providerName) {
      Long noOfSMSSent = new Long(0L);

      try {
         ArrayList smsTables = new ArrayList();
         smsTables.add("ADSSMSProvider");
         smsTables.add("ADSSMSServerConfig");
         Criteria crit = new Criteria(Column.getColumn("ADSSMSProvider", "PROVIDER_NAME"), providerName, 0);
         DataObject obj = CommonUtil.getPersistence().get(smsTables, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("ADSSMSServerConfig");
            noOfSMSSent = Long.parseLong((String)r.get("NO_OF_SMS_SENT"));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return noOfSMSSent;
   }

   public static void setSMSSentCount(String providerName, Long noOfSMSSent) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSSMSProvider", "PROVIDER_NAME"), providerName, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSSMSProvider", c);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("ADSSMSProvider");
            Long providerId = (Long)r.get("PROVIDER_ID");
            JSONObject smsAccount = new JSONObject();
            smsAccount.put("PROVIDER_ID", providerId);
            smsAccount.put("NO_OF_SMS_SENT", noOfSMSSent.toString());
            JSONObject smsSettings = new JSONObject();
            smsSettings.put("PROVIDER_ID", providerId);
            smsSettings.put("SMS_ACCOUNT", smsAccount);
            setSMSSettings(smsSettings);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static Properties getProxySettings() {
      Properties prop = new Properties();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSProxySettings", (Criteria)null);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("ADSProxySettings");

            for (String key : PROXY_PARAMS) {
               String rowValue = (String)r.get(key);
               prop.put(key, rowValue != null ? rowValue : "");
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return prop;
   }

   public static void setProxySettings(Properties prop) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProxySettings", "UNIQUE_ID"), null, 1);
         CommonUtil.getPersistence().delete(c);
         if (!prop.isEmpty()) {
            DataObject obj = CommonUtil.getPersistence().constructDataObject();
            Row r = new Row("ADSProxySettings");

            for (String str : PROXY_PARAMS) {
               r.set(str, (String)prop.get(str));
            }

            obj.addRow(r);
            CommonUtil.getPersistence().add(obj);
         }

         setSystemProxySettings();
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void setSystemProxySettings() {
      setSystemProxySettings(getProxySettings());
   }

   public static void setSystemProxySettings(Properties prop) {
      try {
         for (int i = 0; i < PROXY_PARAMS.length; i++) {
            String str = PROXY_PARAMS[i];
            if (prop.get(str) != null && !"".equals((String)prop.get(str))) {
               System.setProperty(PROXY_PROPS[i], (String)prop.get(str));
            } else {
               System.clearProperty(PROXY_PROPS[i]);
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void toggleHtmlStatus(Boolean toggleTo) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().get("ADSMailSettings", (Criteria)null);
         Row r = dataObject.getFirstRow("ADSMailSettings");
         r.set("ENABLE_HTML_FORMAT", toggleTo);
         dataObject.updateRow(r);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Boolean getDownTimeAlarmStatus() {
      Boolean isDownTimeEnabled = true;

      try {
         Criteria cri = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), com.manageengine.ads.fw.util.CommonUtil.getProductName(), 0);
         DataObject dTDO = CommonUtil.getPersistence().get("ADSDownTimeSettings", cri);
         if (!dTDO.isEmpty()) {
            Row dTRow = dTDO.getFirstRow("ADSDownTimeSettings");
            isDownTimeEnabled = (Boolean)dTRow.get("IS_ENABLED");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return isDownTimeEnabled;
   }

   public static void updateDownTimeAlarm(Boolean isEnabled, String notifcationMode) {
      try {
         JSONObject settings = new JSONObject().put("PRODUCT_NAME", com.manageengine.ads.fw.util.CommonUtil.getProductName());
         settings.put("IS_ENABLED", isEnabled);
         DownTimeAlarm.updateDownTimeSettings(settings, notifcationMode);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static JSONArray getNotifyDaysJSON() {
      JSONArray jArr = new JSONArray();

      try {
         Criteria cri = new Criteria(Column.getColumn("ADSLicenseExpiration", "IS_ENABLED"), true, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSLicenseExpiration", cri);
         Iterator it = obj.getRows("ADSLicenseExpiration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            jArr.put(r.get("DAYS"));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return jArr;
   }

   public static void setNotifyDaysJSON(JSONArray noOfDays) {
      try {
         String[] subject = new String[]{
            "adssp.header.tab_component.license.subject_expired",
            "adssp.header.tab_component.license.subject_expires_today",
            "adssp.header.tab_component.license.subject_expires_tomorrow",
            "adssp.header.tab_component.license.subject_yet_to_expire"
         };
         String[] content = new String[]{
            "adssp.header.tab_component.license.license_expired",
            "adssp.header.tab_component.license.license_expires_today",
            "adssp.header.tab_component.license.license_expires_tomorrow",
            "adssp.header.tab_component.license.license_yet_to_expire"
         };
         String[] subjectAMS = new String[]{
            "adssp.header.tab_component.license.subject_ams_expired",
            "adssp.header.tab_component.license.subject_ams_expires_today",
            "adssp.header.tab_component.license.subject_ams_expires_tomorrow",
            "adssp.header.tab_component.license.subject_ams_yet_to_expire"
         };
         String[] contentAMS = new String[]{
            "adssp.header.tab_component.license.ams_expired",
            "adssp.header.tab_component.license.ams_expires_today",
            "adssp.header.tab_component.license.ams_expires_tomorrow",
            "adssp.header.tab_component.license.ams_yet_to_expire"
         };
         DataObject obj = CommonUtil.getPersistence().constructDataObject();

         for (int i = 0; i < noOfDays.length(); i++) {
            int keyIndex = 2;
            int days = noOfDays.getInt(i);
            if (days > 1) {
               keyIndex = 3;
            } else if (days == 1) {
               keyIndex = 2;
            } else if (days == 0) {
               keyIndex = 1;
            } else if (days < 0) {
               keyIndex = 0;
            }

            Row r = new Row("ADSLicenseExpiration");
            r.set("DAYS", noOfDays.getInt(i));
            r.set("SUBJECT", subject[keyIndex]);
            r.set("CONTENT", content[keyIndex]);
            r.set("SUBJECT_AMS", subjectAMS[keyIndex]);
            r.set("CONTENT_AMS", contentAMS[keyIndex]);
            obj.addRow(r);
         }

         Criteria c = new Criteria(Column.getColumn("ADSLicenseExpiration", "DAYS"), null, 1);
         CommonUtil.getPersistence().delete(c);
         CommonUtil.getPersistence().add(obj);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static void updateUnlimitedLicenseProps() {
      try {
         Properties mailSettings = getMailServerSettings();
         String isLicExpiryEnabled = (String)mailSettings.get("NOTIFY_LICENSE_EXPIRY");
         if (isLicExpiryEnabled.equals("true")) {
            JSONArray licExpiryDays = (JSONArray)mailSettings.get("NOTIFY_LIC_EXPIRY_DAYS");
            if (licExpiryDays == null || licExpiryDays.length() <= 0) {
               SchedulerUtil.setTaskInputAdminStatus("LicenseExpirySchedule", 4);
            }

            LicenseUsageHandler.setUsageCount(new JSONObject("{\"DomainUsers\":[-1]}"));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void setTrobleShootingSteps(String error, String message, JSONObject serverResponse) {
      new JSONArray();
      Connection conn = null;
      Statement stmt = null;
      ResultSet rs = null;
      RelationalAPI relationalAPI = null;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         boolean hasErrorInDB = false;
         JSONArray troubleShootingsSteps = new JSONArray();
         String errorCodeQuery = "select * from SSPErrorCodeDetails where '"
            + StrUtil.queryEscape(error)
            + "' like CONCAT(SERVER_ERROR_CODE,'%') and NOTIFICATION_TYPE='MAIL'";
         String finalCrit = errorCodeQuery + " and SERVER_ERROR_MESSAGE like '%" + StrUtil.queryEscape(message) + "%'";
         conn = RelationalAPI.getInstance().getConnection();
         stmt = conn.createStatement(1004, 1008);
         rs = QueryUtil.executeQuery("Searching ERROR Code along with ERROR Message in DataBase ", stmt, finalCrit);
         if (rs.next()) {
            rs = QueryUtil.executeQuery("Searching ERROR Code along with ERROR Message in DataBase ", stmt, finalCrit);
         } else {
            finalCrit = errorCodeQuery + " and '" + StrUtil.queryEscape(message) + "' like CONCAT('%',SERVER_ERROR_MESSAGE,'%')";
            rs = QueryUtil.executeQuery("Searching ERROR Code along with ERROR Message in DataBase ", stmt, finalCrit);
            if (rs.next()) {
               rs = QueryUtil.executeQuery("Searching ERROR Code along with ERROR Message in DataBase ", stmt, finalCrit);
            } else {
               rs = QueryUtil.executeQuery("Searching ERROR Code alone in DataBase ", stmt, errorCodeQuery);
            }
         }

         while (rs.next()) {
            hasErrorInDB = true;
            String errorDes = rs.getString("ERROR_DESCRIPTION");
            if (!serverResponse.has("responseMsg")) {
               serverResponse.put("responseMsg", errorDes);
            }

            String providerType = rs.getString("PROVIDER_TYPE");
            JSONObject errorJSON = new JSONObject();
            errorJSON.put("tBHeader", providerType);
            errorJSON.put("tBHeaderMsg", StrUtil.encodeURIComponent(message.replaceAll("\n", " ")));
            errorJSON.put("tBMsg", errorDes);
            JSONArray tbSteps = new JSONArray();
            String sspErrorCode = rs.getString("SSP_ERROR_CODE");
            SelectQuery query = new SelectQueryImpl(Table.getTable("SSPErrorTrobleshootingStep"));
            query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "ERROR_CODE"));
            query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "STEPS_ID"));
            query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "TROUBLESHOOTING_STEP"));
            SortColumn sortCol = new SortColumn(Column.getColumn("SSPErrorTrobleshootingStep", "STEPS_ID"), true);
            query.addSortColumn(sortCol);
            Criteria errorCodeCrit = new Criteria(Column.getColumn("SSPErrorTrobleshootingStep", "ERROR_CODE"), sspErrorCode, 0, false);
            query.setCriteria(errorCodeCrit);
            DataObject obj = CommonUtil.getPersistence().get(query);
            if (!obj.isEmpty()) {
               Iterator it = obj.getRows("SSPErrorTrobleshootingStep");

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  String tb = (String)r.get("TROUBLESHOOTING_STEP");
                  tbSteps.put(rb.getString(tb));
               }
            } else {
               tbSteps.put("SMTP Error Code : " + error);
            }

            errorJSON.put("tbSteps", tbSteps);
            troubleShootingsSteps.put(errorJSON);
         }

         if (hasErrorInDB) {
            serverResponse.put("isTroubleShooingExists", hasErrorInDB);
            serverResponse.put("troubleShootingsSteps", troubleShootingsSteps);
         } else {
            serverResponse.put("isTroubleShooingExists", hasErrorInDB);
            serverResponse.put("responseMsg", error);
         }
      } catch (Exception var33) {
         var33.printStackTrace();
      } finally {
         try {
            if (conn != null) {
               conn.close();
            }

            if (rs != null) {
               rs.close();
            }

            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var32) {
            var32.printStackTrace();
         }
      }
   }
}
