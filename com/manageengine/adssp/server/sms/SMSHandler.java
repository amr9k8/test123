package com.manageengine.adssp.server.sms;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.AdminHandler;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.sms.SMSErrorHandler;
import com.adventnet.sym.adsm.common.server.util.EnrollmentNotificationUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.alarm.DownTimeAlarm;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.sms.SMSProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.FormatUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SMSHandler {
   private static volatile SMSHandler instance = null;
   private static Logger logger = Logger.getLogger(SMSHandler.class.getName());
   public static final int UNICODE_CHAR_LIMIT = 63;
   private static final String SMPP_ADDRESS_TON = "[{\"SERVER_VALUE\":0,\"CLIENT_VALUE\":\"adssp.common.text.unknown\"},{\"SERVER_VALUE\":1,\"CLIENT_VALUE\":\"adssp.common.text.international\"},{\"SERVER_VALUE\":2,\"CLIENT_VALUE\":\"adssp.common.text.national\"},{\"SERVER_VALUE\":3,\"CLIENT_VALUE\":\"adssp.common.text.network_specific\"},{\"SERVER_VALUE\":4,\"CLIENT_VALUE\":\"adssp.common.text.sub_number\"},{\"SERVER_VALUE\":5,\"CLIENT_VALUE\":\"adssp.common.text.alphanumeric\"},{\"SERVER_VALUE\":6,\"CLIENT_VALUE\":\"adssp.common.text.abbreviated\"}]";
   private static final String SMPP_ADDRESS_NPI = "[{\"SERVER_VALUE\":0,\"CLIENT_VALUE\":\"adssp.common.text.unknown\"},{\"SERVER_VALUE\":1,\"CLIENT_VALUE\":\"adssp.common.text.isdn\"},{\"SERVER_VALUE\":3,\"CLIENT_VALUE\":\"adssp.common.text.data\"},{\"SERVER_VALUE\":4,\"CLIENT_VALUE\":\"adssp.common.text.telex\"},{\"SERVER_VALUE\":6,\"CLIENT_VALUE\":\"adssp.common.text.land_mobile\"},{\"SERVER_VALUE\":8,\"CLIENT_VALUE\":\"adssp.common.text.national\"},{\"SERVER_VALUE\":9,\"CLIENT_VALUE\":\"adssp.common.text.private\"},{\"SERVER_VALUE\":10,\"CLIENT_VALUE\":\"adssp.common.text.ermes\"},{\"SERVER_VALUE\":14,\"CLIENT_VALUE\":\"adssp.common.text.internet_ip\"},{\"SERVER_VALUE\":18,\"CLIENT_VALUE\":\"adssp.common.text.wap_client_id\"}]";
   private static final String SMTP_CONNECTION_SECURITY = "[{\"SERVER_VALUE\":\"\",\"CLIENT_VALUE\":\"adssp.common.text.none\"},{\"SERVER_VALUE\":\"TLS\",\"CLIENT_VALUE\":\"TLS\"},{\"SERVER_VALUE\":\"SSL\",\"CLIENT_VALUE\":\"SSL\"}]";
   public static final String SUPPORTED_TIME_OUT = "[{\"SERVER_VALUE\":5,\"CLIENT_VALUE\":5},{\"SERVER_VALUE\":10,\"CLIENT_VALUE\":10},{\"SERVER_VALUE\":15,\"CLIENT_VALUE\":15},{\"SERVER_VALUE\":20,\"CLIENT_VALUE\":20},{\"SERVER_VALUE\":25,\"CLIENT_VALUE\":25},{\"SERVER_VALUE\":30,\"CLIENT_VALUE\":30}]";
   public static final String SUPPORTED_BIND_TYPE = "[{\"SERVER_VALUE\":2,\"CLIENT_VALUE\":\"adssp.common.text.bind_transmitter\"},{\"SERVER_VALUE\":9,\"CLIENT_VALUE\":\"adssp.common.text.bind_transceiver\"}]";

   public static SMSHandler getInstance() {
      if (instance == null) {
         synchronized (SMSHandler.class) {
            if (instance == null) {
               instance = new SMSHandler();
            }
         }
      }

      return instance;
   }

   private SMSHandler() {
   }

   public static JSONObject getSMSSettings() {
      JSONObject smsSettings = new JSONObject();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSSMSProvider"));
         selectQuery.addSelectColumn(Column.getColumn("ADSSMSProvider", "PROVIDER_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSSMSProvider", "DISPLAY_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSSMSProvider", "PROVIDER_NAME"));
         DataObject obj = DBUtil.getPersistence().get(selectQuery);
         if (!obj.isEmpty()) {
            JSONArray providers = new JSONArray();
            Iterator providerIt = obj.getRows("ADSSMSProvider");

            while (providerIt.hasNext()) {
               Row providerRow = (Row)providerIt.next();
               Long providerId = (Long)providerRow.get("PROVIDER_ID");
               JSONObject provider = new JSONObject();

               for (Column column : selectQuery.getSelectColumns()) {
                  String cN = column.getColumnName();
                  Object rowValue = providerRow.get(cN);
                  provider.put(cN, rowValue != null ? rowValue : "");
               }

               providers.put(provider);
               Criteria accCri = new Criteria(Column.getColumn("ADSSMSServerConfig", "PROVIDER_ID"), providerId, 0);
               accCri = accCri.and(new Criteria(Column.getColumn("ADSSMSServerConfig", "IS_SELECTED"), true, 0));
               DataObject accDO = CommonUtil.getPersistence(new boolean[0]).get("ADSSMSServerConfig", accCri);
               if (!accDO.isEmpty()) {
                  JSONObject smsAccount = new JSONObject();
                  Row accRow = accDO.getRow("ADSSMSServerConfig");

                  for (Object object : accRow.getColumns()) {
                     String cN = (String)object;
                     Object rowValue = accRow.get(cN);
                     smsAccount.put(cN, rowValue != null ? rowValue : "");
                  }

                  smsSettings.put("SMS_ACCOUNT", smsAccount);
                  Criteria apiCri = new Criteria(Column.getColumn("ADSSMSAPISettings", "PROVIDER_ID"), providerId, 0);
                  DataObject apiDO = CommonUtil.getPersistence(new boolean[0]).get("ADSSMSAPISettings", apiCri);
                  if (!apiDO.isEmpty()) {
                     JSONObject apiSettings = new JSONObject();
                     Row apiRow = apiDO.getFirstRow("ADSSMSAPISettings");

                     for (Object object : apiRow.getColumns()) {
                        String cN = (String)object;
                        Object rowValue = apiRow.get(cN);
                        apiSettings.put(cN, rowValue != null ? rowValue : "");
                     }

                     smsSettings.put("API_SETTINGS", apiSettings);
                  }

                  smsSettings.put("SELECTED_PROVIDER", (String)providerRow.get("PROVIDER_NAME"));
               }
            }

            smsSettings.put("PROVIDERS", providers);
            smsSettings.put("IS_SMS_ADDON_PURCHASED", isSMSAddonConfigured());
            smsSettings.put("CUSTOM_SMS_TYPE", new JSONArray("['HTTP','SMTP','SMPP']"));
            smsSettings.put(
               "ADDRESS_TON",
               new JSONArray(
                  "[{\"SERVER_VALUE\":0,\"CLIENT_VALUE\":\"adssp.common.text.unknown\"},{\"SERVER_VALUE\":1,\"CLIENT_VALUE\":\"adssp.common.text.international\"},{\"SERVER_VALUE\":2,\"CLIENT_VALUE\":\"adssp.common.text.national\"},{\"SERVER_VALUE\":3,\"CLIENT_VALUE\":\"adssp.common.text.network_specific\"},{\"SERVER_VALUE\":4,\"CLIENT_VALUE\":\"adssp.common.text.sub_number\"},{\"SERVER_VALUE\":5,\"CLIENT_VALUE\":\"adssp.common.text.alphanumeric\"},{\"SERVER_VALUE\":6,\"CLIENT_VALUE\":\"adssp.common.text.abbreviated\"}]"
               )
            );
            smsSettings.put(
               "ADDRESS_NPI",
               new JSONArray(
                  "[{\"SERVER_VALUE\":0,\"CLIENT_VALUE\":\"adssp.common.text.unknown\"},{\"SERVER_VALUE\":1,\"CLIENT_VALUE\":\"adssp.common.text.isdn\"},{\"SERVER_VALUE\":3,\"CLIENT_VALUE\":\"adssp.common.text.data\"},{\"SERVER_VALUE\":4,\"CLIENT_VALUE\":\"adssp.common.text.telex\"},{\"SERVER_VALUE\":6,\"CLIENT_VALUE\":\"adssp.common.text.land_mobile\"},{\"SERVER_VALUE\":8,\"CLIENT_VALUE\":\"adssp.common.text.national\"},{\"SERVER_VALUE\":9,\"CLIENT_VALUE\":\"adssp.common.text.private\"},{\"SERVER_VALUE\":10,\"CLIENT_VALUE\":\"adssp.common.text.ermes\"},{\"SERVER_VALUE\":14,\"CLIENT_VALUE\":\"adssp.common.text.internet_ip\"},{\"SERVER_VALUE\":18,\"CLIENT_VALUE\":\"adssp.common.text.wap_client_id\"}]"
               )
            );
            smsSettings.put(
               "SMTP_CONNECTION_SECURITY",
               new JSONArray(
                  "[{\"SERVER_VALUE\":\"\",\"CLIENT_VALUE\":\"adssp.common.text.none\"},{\"SERVER_VALUE\":\"TLS\",\"CLIENT_VALUE\":\"TLS\"},{\"SERVER_VALUE\":\"SSL\",\"CLIENT_VALUE\":\"SSL\"}]"
               )
            );
            smsSettings.put(
               "SUPPORTED_TIME_OUT",
               new JSONArray(
                  "[{\"SERVER_VALUE\":5,\"CLIENT_VALUE\":5},{\"SERVER_VALUE\":10,\"CLIENT_VALUE\":10},{\"SERVER_VALUE\":15,\"CLIENT_VALUE\":15},{\"SERVER_VALUE\":20,\"CLIENT_VALUE\":20},{\"SERVER_VALUE\":25,\"CLIENT_VALUE\":25},{\"SERVER_VALUE\":30,\"CLIENT_VALUE\":30}]"
               )
            );
            smsSettings.put(
               "SUPPORTED_BIND_TYPE",
               new JSONArray(
                  "[{\"SERVER_VALUE\":2,\"CLIENT_VALUE\":\"adssp.common.text.bind_transmitter\"},{\"SERVER_VALUE\":9,\"CLIENT_VALUE\":\"adssp.common.text.bind_transceiver\"}]"
               )
            );
            boolean isMailServerConfigured = MailHandler.isMailConfigured();
            smsSettings.put("IS_MAIL_SERVER_CONFIGURED", isMailServerConfigured);
            JSONObject mailSettings = MailHandler.getMailSettings();
            String adminMail = mailSettings.has("FROM_MAIL_ID") ? mailSettings.optString("FROM_MAIL_ID", null) : "";
            smsSettings.put("ADMIN_FROM_ADDRESS", adminMail);
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, "Exception in getSMSSettings :" + var20.getMessage());
      }

      return smsSettings;
   }

   public static void setSMSSettings(JSONObject smsSettings) {
      try {
         Long providerId = smsSettings.getLong("PROVIDER_ID");
         if (!smsSettings.isNull("API_SETTINGS")) {
            JSONObject jsonObj = smsSettings.getJSONObject("API_SETTINGS");
            if (!jsonObj.isNull("API_TYPE")) {
               String apiType = jsonObj.optString("API_TYPE", null);
               Criteria c = new Criteria(Column.getColumn("ADSSMSAPISettings", "PROVIDER_ID"), providerId, 0);
               c = c.and(new Criteria(Column.getColumn("ADSSMSAPISettings", "API_TYPE"), apiType, 0));
               DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSSMSAPISettings", c);
               Row r = !obj.isEmpty() ? obj.getRow("ADSSMSAPISettings") : new Row("ADSSMSAPISettings");
               Iterator keys = jsonObj.keys();

               while (keys.hasNext()) {
                  String key = (String)keys.next();
                  if (!"".equalsIgnoreCase(jsonObj.optString(key, null))) {
                     r.set(key, jsonObj.get(key));
                  } else {
                     r.set(key, null);
                  }
               }

               if (!obj.isEmpty()) {
                  obj.updateRow(r);
                  CommonUtil.getPersistence(new boolean[0]).update(obj);
               } else {
                  obj.addRow(r);
                  CommonUtil.getPersistence(new boolean[0]).add(obj);
               }
            }
         }

         if (!smsSettings.isNull("SMS_ACCOUNT")) {
            DataObject obj = null;
            JSONObject jsonObj = smsSettings.getJSONObject("SMS_ACCOUNT");
            if (!jsonObj.isNull("IS_SELECTED")) {
               obj = CommonUtil.getPersistence(new boolean[0]).get("ADSSMSServerConfig", (Criteria)null);
               if (!obj.isEmpty()) {
                  Iterator rows = obj.getRows("ADSSMSServerConfig");

                  while (rows.hasNext()) {
                     Row r = (Row)rows.next();
                     r.set("IS_SELECTED", Boolean.FALSE);
                     obj.updateRow(r);
                  }

                  CommonUtil.getPersistenceLite().update(obj);
               }
            }

            Criteria c = new Criteria(Column.getColumn("ADSSMSServerConfig", "PROVIDER_ID"), providerId, 0);
            obj = CommonUtil.getPersistence(new boolean[0]).get("ADSSMSServerConfig", c);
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
               CommonUtil.getPersistence(new boolean[0]).update(obj);
            } else {
               r.set("NO_OF_SMS_SENT", "0");
               obj.addRow(r);
               CommonUtil.getPersistence(new boolean[0]).add(obj);
            }

            DownTimeAlarm.storeConfig();
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static String sendSMS(String mobileNo, String msg) {
      return sendSMS(new String[]{mobileNo}, msg);
   }

   public static String sendSMS(String[] mobileNos, String msg) {
      String statusMessage = "";
      new HashMap();

      try {
         JSONObject smsSettings = getSMSSettings();
         if (!smsSettings.isNull("SELECTED_PROVIDER")) {
            String selectedProvider = smsSettings.optString("SELECTED_PROVIDER", null);
            JSONObject accDetails = smsSettings.getJSONObject("SMS_ACCOUNT");
            String errorStatus = getCreditAvailableErrorStatus(selectedProvider, msg, accDetails);
            if (errorStatus != null) {
               return errorStatus;
            }

            Class classToInvoke = null;
            JSONArray providers = smsSettings.getJSONArray("PROVIDERS");

            for (int i = 0; i < providers.length(); i++) {
               JSONObject provider = providers.getJSONObject(i);
               if (selectedProvider.equals(provider.optString("PROVIDER_NAME", null))) {
                  classToInvoke = Class.forName(getProviderClass(provider.optString("PROVIDER_NAME", null)).trim());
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
               Properties proxySettings = JSONUtil.getProperties(proxySet);
               if (!proxySettings.isEmpty()) {
                  providerProps.put("PROXY_SETTINGS", proxySettings);
               }
            }

            Properties msgProps = new Properties();
            msgProps.put("NUMBERS", mobileNos);
            msgProps.put("MESSAGE", msg);
            HashMap prop = sendSMS(classToInvoke, providerProps, msgProps);
            statusMessage = (String)prop.get("statusMessage");
            boolean isMsgSent = (Boolean)prop.get("isMsgSent");
            if (isMsgSent) {
               setSMSSentCount(selectedProvider, msg, accDetails);
            }
         } else {
            statusMessage = "adssp.admin.server_settings.no_provider_configured";
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, "Exception in sendSMS:" + var16);
      }

      return statusMessage;
   }

   public static HashMap sendSMS(Class classToInvoke, Properties providerProps, Properties msgProps) {
      HashMap prop = new HashMap();
      Boolean isMsgSent = true;
      String statusMessage = "";

      try {
         SMSProvider providerClass = (SMSProvider)classToInvoke.newInstance();
         providerClass.setSMSProperties(providerProps, msgProps);
         providerClass.sendSMS();
         Method[] methods = classToInvoke.getDeclaredMethods();

         for (Method method : methods) {
            if (method.getName().equalsIgnoreCase("isMsgSent")) {
               isMsgSent = providerClass.isMsgSent();
            }
         }

         statusMessage = providerClass.getDeliveryStatus();
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception in sendSMS:" + var12);
      }

      prop.put("isMsgSent", isMsgSent);
      prop.put("statusMessage", statusMessage);
      return prop;
   }

   public static boolean isSMSAddonConfigured() {
      try {
         ArrayList smsTables = new ArrayList();
         smsTables.add("ADSSMSProvider");
         smsTables.add("ADSSMSAPISettings");
         Criteria crit = new Criteria(Column.getColumn("ADSSMSProvider", "PROVIDER_NAME"), "Clickatell", 0, false);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(smsTables, crit);
         if (!obj.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static boolean isSMSConfigured() {
      return getSMSSettings().has("SELECTED_PROVIDER");
   }

   public static boolean isSMSServerConfigured(Long providerId) throws Exception {
      Criteria accCri = new Criteria(Column.getColumn("ADSSMSServerConfig", "PROVIDER_ID"), providerId, 0);
      accCri = accCri.and(new Criteria(Column.getColumn("ADSSMSServerConfig", "IS_SELECTED"), true, 0));
      DataObject accDO = CommonUtil.getPersistence(new boolean[0]).get("ADSSMSServerConfig", accCri);
      return !accDO.isEmpty();
   }

   public static Long getProviderId(String providerName) {
      return (Long)getProviderData("PROVIDER_NAME", providerName, "PROVIDER_ID");
   }

   public static String getProviderName(Long providerId) {
      return (String)getProviderData("PROVIDER_ID", providerId, "PROVIDER_NAME");
   }

   public static String getProviderClass(String providerName) {
      return (String)getProviderData("PROVIDER_NAME", providerName, "CLASS_NAME");
   }

   public static Object getProviderData(String criteriaColumnName, Object criteriaColumnValue, String respColumnName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSSMSProvider", criteriaColumnName), criteriaColumnValue, 0);
         Row row = DBUtil.getFirstRow("ADSSMSProvider", c);
         if (row != null) {
            return row.get(respColumnName);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getProviderData : " + var5.getMessage(), (Throwable)var5);
      }

      return null;
   }

   public static JSONObject getServerResponse(String error, String type) {
      JSONObject serverResponse = new JSONObject();

      try {
         if (error.equalsIgnoreCase("adssp.common.text.smssent")) {
            serverResponse.put("isResponseFailure", false);
            serverResponse.put("isTroubleShooingExists", false);
            serverResponse.put("responseMsg", error);
            return serverResponse;
         }

         serverResponse.put("isResponseFailure", true);
         serverResponse.put("isTroubleShooingExists", false);
         setTrobleShootingSteps(error, serverResponse, type);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return serverResponse;
   }

   public static void setTrobleShootingSteps(String error, JSONObject serverResponse, String type) {
      new JSONArray();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         boolean hasErrorInDB = false;
         JSONArray troubleShootingsSteps = new JSONArray();
         Criteria crit = new Criteria(Column.getColumn("SSPErrorCodeDetails", "SERVER_ERROR_CODE"), error, 2);
         crit = crit.and(new Criteria(Column.getColumn("SSPErrorCodeDetails", "PROVIDER_TYPE"), type, 2));
         DataObject dObj = DataAccess.get("SSPErrorCodeDetails", crit);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("SSPErrorCodeDetails");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               hasErrorInDB = true;
               String errorDes = (String)r.get("ERROR_DESCRIPTION");
               if (!serverResponse.has("responseMsg")) {
                  serverResponse.put("responseMsg", errorDes);
               }

               String providerType = (String)r.get("PROVIDER_TYPE");
               JSONObject errorJSON = new JSONObject();
               errorJSON.put("tBHeader", providerType);
               errorJSON.put("tBHeaderMsg", (String)r.get("SERVER_ERROR_MESSAGE"));
               errorJSON.put("tBMsg", errorDes);
               JSONArray tbSteps = new JSONArray();
               String sspErrorCode = (String)r.get("SSP_ERROR_CODE");
               SelectQuery query = new SelectQueryImpl(Table.getTable("SSPErrorTrobleshootingStep"));
               query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "ERROR_CODE"));
               query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "STEPS_ID"));
               query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "TROUBLESHOOTING_STEP"));
               SortColumn sortCol = new SortColumn(Column.getColumn("SSPErrorTrobleshootingStep", "STEPS_ID"), true);
               query.addSortColumn(sortCol);
               Criteria errorCodeCrit = new Criteria(Column.getColumn("SSPErrorTrobleshootingStep", "ERROR_CODE"), sspErrorCode, 0, false);
               query.setCriteria(errorCodeCrit);
               DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(query);
               if (!obj.isEmpty()) {
                  Iterator it1 = obj.getRows("SSPErrorTrobleshootingStep");

                  while (it1.hasNext()) {
                     Row r1 = (Row)it1.next();
                     String tb = (String)r1.get("TROUBLESHOOTING_STEP");
                     tbSteps.put(tb);
                  }
               } else {
                  tbSteps.put("Server Error Code : " + error);
               }

               errorJSON.put("tbSteps", tbSteps);
               troubleShootingsSteps.put(errorJSON);
            }
         }

         if (hasErrorInDB) {
            serverResponse.put("isTroubleShooingExists", hasErrorInDB);
            serverResponse.put("troubleShootingsSteps", troubleShootingsSteps);
         } else {
            serverResponse.put("isTroubleShooingExists", hasErrorInDB);
            serverResponse.put("responseMsg", rb.getString(error));
         }
      } catch (Exception var23) {
         var23.printStackTrace();
      }
   }

   public static String getProviderName(String providerName, String accessParams) throws Exception {
      String type = "";
      String customSMSType = "";
      if (!"GSMModem".equalsIgnoreCase(providerName) && !"Modem".equalsIgnoreCase(providerName)) {
         try {
            customSMSType = new JSONObject(accessParams).optString("CUSTOM_SMS_TYPE", null);
         } catch (Exception var6) {
            customSMSType = accessParams;
         }

         if ("Clickatell".equalsIgnoreCase(providerName)) {
            return SMSHandler.SMS_PROVIDERS.CLICKATELL.toString();
         } else if ("SMPP".equalsIgnoreCase(customSMSType) && "Custom".equalsIgnoreCase(providerName)) {
            return SMSHandler.SMS_PROVIDERS.SMPP.toString();
         } else if ("HTTP".equalsIgnoreCase(customSMSType) && "Custom".equalsIgnoreCase(providerName)) {
            return SMSHandler.SMS_PROVIDERS.HTTP.toString();
         } else {
            return "SMTP".equalsIgnoreCase(customSMSType) && "Custom".equalsIgnoreCase(providerName) ? SMSHandler.SMS_PROVIDERS.SMTP.toString() : type;
         }
      } else {
         return SMSHandler.SMS_PROVIDERS.GSMModem.toString();
      }
   }

   public static String getCreditAvailableErrorStatus(String providerName, String message, JSONObject accDetails) throws Exception {
      try {
         Long noOfSMSSent = Long.parseLong(accDetails.optString("NO_OF_SMS_SENT", null));
         String licensedProvider = LicenseManager.getInstance().getLicenseProperty("SMSGateway", "ProviderName");
         if (providerName.equals(licensedProvider)) {
            Long noOfSMSPurchased = Long.parseLong(LicenseManager.getInstance().getLicenseProperty("SMSGateway", "NumberOfSMS"));
            Long balanceLeft = noOfSMSPurchased - noOfSMSSent;
            if (balanceLeft <= 0L) {
               return "adssp.sms_gateway.common.no_credit_left";
            }

            int concatCount = StringUtil.stringSplitCount(message, 63);
            if (balanceLeft - concatCount < 0L) {
               return "adssp.admin.server_settings.smssettings.error_description221";
            }
         }

         return null;
      } catch (Exception var8) {
         var8.printStackTrace();
         return "adssp.admin.server_settings.smssettings.error_description221";
      }
   }

   public static void setSMSSentCount(String providerName, String message, JSONObject accDetails) {
      try {
         Long noOfSMSSent = Long.parseLong(accDetails.optString("NO_OF_SMS_SENT", null));
         String licensedProvider = com.adventnet.sym.adsm.common.server.util.CommonUtil.getLicenseProperty("SMSGateway", "ProviderName");
         if (providerName.equals(licensedProvider)) {
            int concatCount = StringUtil.stringSplitCount(message, 63);
            noOfSMSSent = noOfSMSSent + concatCount;
            setSMSSentCount(providerName, noOfSMSSent);
            accDetails.put("NO_OF_SMS_SENT", noOfSMSSent.toString());
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            String notifyAdmin = accDetails.optString("NOTIFY_ADMIN", null);
            String threshold = accDetails.optString("ACCOUNT_THRESHOLD", null);
            String adminMailId = accDetails.optString("EMAIL_ID", null);
            Long noOfSMSPurchased = Long.parseLong(com.adventnet.sym.adsm.common.server.util.CommonUtil.getLicenseProperty("SMSGateway", "NumberOfSMS"));
            Long balanceLeft = noOfSMSPurchased - noOfSMSSent;
            if (notifyAdmin.equals("1") && balanceLeft <= Long.parseLong(threshold)) {
               HashMap map = new HashMap();
               map.put("MAIL_IDS", adminMailId.split(","));
               map.put("MAIL_SUBJECT", rb.getString("adssp.admin.server_settings.sms_balance_alert_sub"));
               map.put("MAIL_CONTENT", rb.getString("adssp.admin.server_settings.sms_balance_alert_body"));
               Hashtable auditProps = new Hashtable();

               try {
                  String status = SendMailAPI.getInstance().sendMail(map, auditProps, ServerUtil.getMailServerSettings());
                  AuditAPI.notifyDeliveryReport(
                     adminMailId,
                     "ADSelfService Plus Authentication",
                     "",
                     "adssp.reports.audit_report.notification_delivery_report.clickatell_credit_notification",
                     "adssp.reports.audit_report.notification_delivery_report.category.admin",
                     "adssp.reports.audit_report.notification_delivery_report.mail",
                     status,
                     adminMailId
                  );
                  logger.log(Level.INFO, "Send notification to admin");
               } catch (Exception var15) {
                  logger.log(Level.SEVERE, "::Exception in setSmsCount ", (Throwable)var15);
               }

               logger.log(Level.INFO, "Send notification to admin");
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }
   }

   public static Long getSMSSentCount(String providerName) {
      Long noOfSMSSent = new Long(0L);

      try {
         ArrayList smsTables = new ArrayList();
         smsTables.add("ADSSMSProvider");
         smsTables.add("ADSSMSServerConfig");
         Criteria crit = new Criteria(Column.getColumn("ADSSMSProvider", "PROVIDER_NAME"), providerName, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(smsTables, crit);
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
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSSMSProvider", c);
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

   public void sendSMSNotification(ArrayList userList, String smsContent, String domainName) {
      try {
         String smsType = getSMSProviderType();
         SMSHandler.Action smsAction = new SMSHandler.Action(userList, smsContent, domainName, smsType);
         smsAction.start();
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "::Exception in sendSMSNotification::", (Throwable)var6);
      }
   }

   public static String getSMSProviderType() {
      String name = "";

      try {
         JSONObject smsSettingsCofigured = getSMSSettings();
         if (smsSettingsCofigured.has("API_SETTINGS")) {
            JSONObject smsSettings = smsSettingsCofigured.getJSONObject("API_SETTINGS");
            String providerName = smsSettingsCofigured.optString("SELECTED_PROVIDER", null);
            String accessParams = smsSettings.optString("ACCESS_PARAM", null);
            name = getProviderName(providerName, accessParams);
         }

         return name;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getProviderName", (Throwable)var5);
         return name;
      }
   }

   class ADSSMSPROVIDER_TABLE {
      public static final String NAME = "ADSSMSProvider";
      public static final String PROVIDER_ID = "PROVIDER_ID";
      public static final String PROVIDER_NAME = "PROVIDER_NAME";
      public static final String CLASS_NAME = "CLASS_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
   }

   public class Action extends Thread {
      private ArrayList userList;
      private String smsContent;
      private String domainName;
      private String smsType;

      public Action(ArrayList userList, String smsContent, String domainName, String smsType) {
         this.userList = userList;
         this.smsContent = smsContent;
         this.domainName = domainName;
         this.smsType = smsType;
      }

      public void addAuditList(
         Hashtable updateStatus,
         String notificationType,
         String status,
         String domainName,
         Long smsSentTime,
         String actionName,
         String samAccountName,
         String objectGUID,
         String scheduleName,
         Object sentTo
      ) {
         Hashtable smsAuditProps = updateStatus.getOrDefault(objectGUID, new Hashtable());
         smsAuditProps.put("NOTIFICATION_TYPE", notificationType);
         smsAuditProps.put("STATUS", status);
         smsAuditProps.put("DOMAIN_NAME", domainName);
         smsAuditProps.put("DELIVERED_TIME", System.currentTimeMillis());
         smsAuditProps.put("MAIL_SENT_TIME", smsSentTime);
         smsAuditProps.put("ACTION_NAME", actionName);
         smsAuditProps.put("NAME", samAccountName);
         smsAuditProps.put("SCHEDULE_NAME", scheduleName);
         smsAuditProps.put("NOTIFICATION_SENT_TO", sentTo);
         updateStatus.put(objectGUID, smsAuditProps);
      }

      @Override
      public void run() {
         Hashtable updateStatus = new Hashtable();
         ArrayList successList = new ArrayList();
         String accessURL = AdminHandler.getAccessURL();

         for (int i = 0; i < this.userList.size(); i++) {
            try {
               Properties p = (Properties)this.userList.get(i);
               ArrayList mobileNos = (ArrayList)p.get("contact") != null ? (ArrayList)p.get("contact") : new ArrayList();
               ArrayList secMobileNos = (ArrayList)p.get("secContact") != null ? (ArrayList)p.get("secContact") : new ArrayList();
               JSONObject sentToObject = new JSONObject();
               String smsContent = this.smsContent;
               String name = (String)p.get("name");
               String samAccountName = (String)p.get("samAccountName");
               String objectGUID = (String)p.get("objectGUID");
               String actionName = (String)p.get("actionName");
               String scheduleName = (String)p.getOrDefault("scheduleName", "");
               Long smsSentTime = System.currentTimeMillis();
               String notificationType = "adssp.reports.audit_report.notification_delivery_report.sms";
               Boolean isSmsNotificationSent = false;
               if (name == null) {
                  name = samAccountName;
               }

               Boolean notifySecondary = ADSSPPersUtil.getSymParamInBool("NOTIFY_SECONDARY_MOBILE");
               Hashtable keyPairValue = new Hashtable();
               keyPairValue.put("userName", name);
               keyPairValue.put("accessURL", accessURL);
               if (!StringUtil.isEmpty(objectGUID)) {
                  smsContent = FormatUtil.getNameFormats(this.domainName, smsContent, objectGUID, "objectGUID", keyPairValue);
               } else {
                  objectGUID = name;
                  smsContent = FormatUtil.getNameFormats(this.domainName, smsContent, keyPairValue);
               }

               HashSet<String> uniqueMobileNumbers = new LinkedHashSet<>(mobileNos);
               secMobileNos.removeAll(mobileNos);

               for (Object mobileNo : uniqueMobileNumbers) {
                  String responseMsg = String.valueOf(SMSHandler.sendSMS((String)mobileNo, smsContent));
                  JSONObject serverResponseDetails = SMSErrorHandler.getServerResponse(responseMsg, this.smsType);
                  responseMsg = serverResponseDetails.optString("responseMsg", null);
                  AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, responseMsg, (String)mobileNo);
                  this.addAuditList(
                     updateStatus,
                     notificationType,
                     responseMsg,
                     this.domainName,
                     smsSentTime,
                     actionName,
                     samAccountName,
                     objectGUID,
                     scheduleName,
                     sentToObject
                  );
                  if (responseMsg.equals("adssp.common.text.smssent")) {
                     isSmsNotificationSent = true;
                     if (!notifySecondary) {
                        break;
                     }
                  }
               }

               if (notifySecondary) {
                  for (Object mobileNox : secMobileNos) {
                     String responseMsg = String.valueOf(SMSHandler.sendSMS((String)mobileNox, smsContent));
                     JSONObject serverResponseDetails = SMSErrorHandler.getServerResponse(responseMsg, this.smsType);
                     responseMsg = serverResponseDetails.optString("responseMsg", null);
                     AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, responseMsg, (String)mobileNox);
                     this.addAuditList(
                        updateStatus,
                        notificationType,
                        responseMsg,
                        this.domainName,
                        smsSentTime,
                        actionName,
                        samAccountName,
                        objectGUID,
                        scheduleName,
                        sentToObject
                     );
                     if (responseMsg.equals("adssp.common.text.smssent")) {
                        isSmsNotificationSent = true;
                     }
                  }
               }

               if (isSmsNotificationSent) {
                  Properties guidProp = new Properties();
                  guidProp.setProperty("objectGUID", objectGUID);
                  successList.add(guidProp);
               }
            } catch (Exception var25) {
               SMSHandler.logger.log(Level.SEVERE, "Exception in SMSAction:Action", (Throwable)var25);
            }
         }

         AuditAPI.getInstance();
         AuditAPI.addNotificationAuditLogs(updateStatus);
         EnrollmentNotificationUtil.addToEnrollDeliveryStatus(successList, this.domainName);
      }
   }

   class ERROR_TABLE {
      public static final String NAME = "SSPErrorCodeDetails";
      public static final String SSP_ERROR_CODE = "SSP_ERROR_CODE";
      public static final String SERVER_ERROR_CODE = "SERVER_ERROR_CODE";
      public static final String SERVER_ERROR_MESSAGE = "SERVER_ERROR_MESSAGE";
      public static final String NOTIFICATION_TYPE = "NOTIFICATION_TYPE";
      public static final String PROVIDER_TYPE = "PROVIDER_TYPE";
      public static final String ERROR_DESCRIPTION = "ERROR_DESCRIPTION";
   }

   public static enum SMS_PROVIDERS {
      GSMModem,
      CLICKATELL,
      SMTP,
      HTTP,
      SMPP;
   }

   class TROUBLESHOOT_TABLE {
      public static final String NAME = "SSPErrorTrobleshootingStep";
      public static final String STEPS_ID = "STEPS_ID";
      public static final String ERROR_CODE = "ERROR_CODE";
      public static final String TROUBLESHOOTING_STEP = "TROUBLESHOOTING_STEP";
   }
}
