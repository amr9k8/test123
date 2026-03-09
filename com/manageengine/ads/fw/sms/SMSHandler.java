package com.manageengine.ads.fw.sms;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.alarm.DownTimeAlarm;
import com.manageengine.ads.fw.onpremise.audit.AuditInterface;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class SMSHandler implements SMSInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static ADSResourceBundle rb;
   private static String smppTimeOut;
   private static final String SMTP_CONNECTION_SECURITY = "[{\"SERVER_VALUE\":\"\",\"CLIENT_VALUE\":\"None\"},{\"SERVER_VALUE\":\"SSL\",\"CLIENT_VALUE\":\"SSL\"},{\"SERVER_VALUE\":\"TLS\",\"CLIENT_VALUE\":\"TLS\"}]";
   private static final String CUSTOM_SMS_TYPE = "[{\"SERVER_VALUE\":HTTP,\"CLIENT_VALUE\":\"HTTP\"},{\"SERVER_VALUE\":SMTP,\"CLIENT_VALUE\":\"SMTP\"},{\"SERVER_VALUE\":SMPP,\"CLIENT_VALUE\":\"SMPP\"}]";

   public static boolean isSMSConfigured() {
      boolean result = Boolean.FALSE;

      try {
         JSONObject smsSettings = getSMSSettings();
         if (smsSettings.has("SELECTED_PROVIDER")) {
            result = Boolean.TRUE;
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return result;
   }

   public static JSONObject getSMSSettings() {
      JSONObject smsSettings = new JSONObject();

      try {
         SMSInterface smsHandler = ADSObjectBuilder.getInstance().getSMSHandlerImpl();
         smsSettings = smsHandler.getSMSServerSettings();
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in getSMSSettings :" + var2.getMessage());
      }

      return smsSettings;
   }

   public static void setSMSSettings(JSONObject smsSettings) {
      try {
         SMSInterface smsHandler = ADSObjectBuilder.getInstance().getSMSHandlerImpl();
         smsHandler.setSMSServerSettings(smsSettings);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in setSMSSettings :", (Throwable)var2);
      }
   }

   public static Long getProviderId(String providerName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSSMSProvider", "PROVIDER_NAME"), providerName, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSSMSProvider", c);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("ADSSMSProvider");
            return (Long)r.get("PROVIDER_ID");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getProviderId : ", (Throwable)var4);
      }

      return null;
   }

   public static String getProviderName(Long providerId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSSMSProvider", "PROVIDER_ID"), providerId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSSMSProvider", c);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("ADSSMSProvider");
            return (String)r.get("PROVIDER_NAME");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getProviderName : ", (Throwable)var4);
      }

      return null;
   }

   public static JSONObject sendBulkSMS(JSONObject smsSettings) throws Exception {
      JSONObject response = new JSONObject();
      String msg = smsSettings.optString("MESSAGE", null);
      JSONArray mobileNos = smsSettings.getJSONArray("MOBILE_NOS");
      int totalMobileNos = mobileNos.length();
      int successCount = 0;
      JSONArray bulkSMSStatus = new JSONArray();
      String status = null;

      for (int i = 0; i < mobileNos.length(); i++) {
         JSONObject statusMessage = new JSONObject();
         String mobileNo = mobileNos.optString(i, null);
         String statusMsg = sendSMS(mobileNo, msg);
         if (statusMsg.equals("ads.admin.server_settings.sms_settings.no_provider_configured")) {
            break;
         }

         int statusCode;
         if (statusMsg.equals("ads.common.text.smssent")) {
            status = "SUCCESS";
            statusCode = 0;
            successCount++;
         } else {
            status = "FAILED";
            statusCode = 65535;
         }

         statusMessage.put("RECIPIENT", mobileNo);
         statusMessage.put("STATUS", status);
         statusMessage.put("MESSAGE", statusMsg);
         statusMessage.put("STATUS_CODE", statusCode);
         bulkSMSStatus.put(statusMessage);
      }

      if (successCount == totalMobileNos) {
         response.put("STATUS_MESSAGE", "SUCCESS");
         response.put("STATUS_CODE", 0);
      } else if (successCount == 0) {
         response.put("STATUS_MESSAGE", "FAILED");
         response.put("STATUS_CODE", 65535);
      } else {
         response.put("STATUS_MESSAGE", "PARTIAL SUCCESS");
         response.put("STATUS_CODE", 7425);
         response.put("SMS_STATUS", bulkSMSStatus);
      }

      response.put("SUCCESS_COUNT", successCount);
      return response;
   }

   public static String sendSMS(String mobileNo, String msg) {
      return sendSMS(new String[]{mobileNo}, msg);
   }

   public static String sendSMS(String[] mobileNos, String msg) {
      String statusMessage = "";
      new HashMap();

      try {
         SMSInterface smsHandler = ADSObjectBuilder.getInstance().getSMSHandlerImpl();
         JSONObject smsSettings = smsHandler.getSMSServerSettings();
         if (!smsSettings.isNull("SELECTED_PROVIDER")) {
            String selectedProvider = smsSettings.optString("SELECTED_PROVIDER", null);
            Class classToInvoke = null;
            JSONArray providers = smsSettings.getJSONArray("PROVIDERS");

            for (int i = 0; i < providers.length(); i++) {
               JSONObject provider = providers.getJSONObject(i);
               if (selectedProvider.equals(provider.optString("PROVIDER_NAME", null))) {
                  classToInvoke = Class.forName(provider.optString("CLASS_NAME").trim());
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
         } else {
            statusMessage = "ads.admin.server_settings.sms_settings.no_provider_configured";
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception in sendSMS:" + var14);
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

   public static String sendTestSMS(String mobileNos, String msg, JSONObject smsSettings) {
      String statusMessage = "";
      new HashMap();

      try {
         if (!smsSettings.isNull("SELECTED_PROVIDER")) {
            String selectedProvider = smsSettings.optString("SELECTED_PROVIDER", null);
            Class classToInvoke = null;
            JSONArray providers = smsSettings.getJSONArray("PROVIDERS");

            for (int i = 0; i < providers.length(); i++) {
               JSONObject provider = providers.getJSONObject(i);
               if (selectedProvider.equals(provider.optString("PROVIDER_NAME", null))) {
                  classToInvoke = Class.forName(provider.optString("CLASS_NAME").trim());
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
            msgProps.put("NUMBERS", new String[]{mobileNos});
            msgProps.put("MESSAGE", msg);
            HashMap prop = sendSMS(classToInvoke, providerProps, msgProps);
            statusMessage = (String)prop.get("statusMessage");
         } else {
            statusMessage = "ads.admin.server_settings.sms_settings.no_provider_configured";
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "Exception in sendTestSMS:" + var13);
      }

      return statusMessage;
   }

   @Override
   public JSONObject getSMSServerSettings() {
      JSONObject smsSettings = new JSONObject();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSSMSProvider", (Criteria)null);
         if (!obj.isEmpty()) {
            JSONArray providers = new JSONArray();
            Iterator providerIt = obj.getRows("ADSSMSProvider");
            DataObject dObj = CommonUtil.getPersistence().get("ADSSMSServerConfig", (Criteria)null);
            boolean isServerConfigured = !dObj.isEmpty();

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
               boolean isConfigured = false;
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
                  isConfigured = true;
               }

               if (isConfigured || !isServerConfigured) {
                  Criteria apiCri = new Criteria(Column.getColumn("ADSSMSAPISettings", "PROVIDER_ID"), providerId, 0);
                  DataObject apiDO = CommonUtil.getPersistence().get("ADSSMSAPISettings", apiCri);
                  if (!apiDO.isEmpty()) {
                     JSONObject apiSettings = new JSONObject();
                     Row apiRow = apiDO.getFirstRow("ADSSMSAPISettings");

                     for (Object object : apiRow.getColumns()) {
                        String cN = (String)object;
                        Object rowValue = apiRow.get(cN);
                        apiSettings.put(cN, rowValue != null ? rowValue : "");
                     }

                     smsSettings.put("API_SETTINGS", apiSettings);
                     isConfigured = true;
                  }
               }

               if (isConfigured) {
                  smsSettings.put("SELECTED_PROVIDER", (String)providerRow.get("PROVIDER_NAME"));
                  smsSettings.put("DISPLAY_NAME", (String)providerRow.get("DISPLAY_NAME"));
               }
            }

            smsSettings.put("PROVIDERS", providers);
            smsSettings.put(
               "CUSTOM_SMS_TYPE",
               new JSONArray(
                  "[{\"SERVER_VALUE\":HTTP,\"CLIENT_VALUE\":\"HTTP\"},{\"SERVER_VALUE\":SMTP,\"CLIENT_VALUE\":\"SMTP\"},{\"SERVER_VALUE\":SMPP,\"CLIENT_VALUE\":\"SMPP\"}]"
               )
            );
            logger.log(
               Level.INFO,
               "CustomTypes : [{\"SERVER_VALUE\":HTTP,\"CLIENT_VALUE\":\"HTTP\"},{\"SERVER_VALUE\":SMTP,\"CLIENT_VALUE\":\"SMTP\"},{\"SERVER_VALUE\":SMPP,\"CLIENT_VALUE\":\"SMPP\"}]"
            );
            smsSettings.put("RESPONSE_TYPE", this.getResponseType());
            smsSettings.put("ESME_BIND_TYPE", this.getBindTypes());
            smsSettings.put("SMPP_TIME_OUT", new JSONArray(smppTimeOut));
            smsSettings.put("ADDRESS_TON", this.getSMPPAddressTon());
            smsSettings.put("ADDRESS_NPI", this.getSMPPAddressNPI());
            smsSettings.put(
               "SMTP_CONNECTION_SECURITY",
               new JSONArray(
                  "[{\"SERVER_VALUE\":\"\",\"CLIENT_VALUE\":\"None\"},{\"SERVER_VALUE\":\"SSL\",\"CLIENT_VALUE\":\"SSL\"},{\"SERVER_VALUE\":\"TLS\",\"CLIENT_VALUE\":\"TLS\"}]"
               )
            );
            boolean isMailServerConfigured = MailHandler.isMailConfigured();
            smsSettings.put("IS_MAIL_SERVER_CONFIGURED", isMailServerConfigured);
            smsSettings.put("IS_MODERN_MAIL_SERVER_ENABLED", MailHandler.isModernMailSettingEnabled(CommonUtil.getProductId()) ? true : null);
         }
      } catch (Exception var21) {
         logger.log(Level.INFO, "Exception in getSMSSettings :" + var21.getMessage());
      }

      return smsSettings;
   }

   private JSONArray getSMPPAddressNPI() {
      ADSResourceBundle resourceBundle = this.getResourceBundle();
      String SMPP_ADDRESS_NPI = "[{\"SERVER_VALUE\":0,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_ton.unknown")
         + "},{\"SERVER_VALUE\":1,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.isdn")
         + "},{\"SERVER_VALUE\":3,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.data")
         + "},{\"SERVER_VALUE\":4,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.telex")
         + "},{\"SERVER_VALUE\":6,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.land_mobile")
         + "},{\"SERVER_VALUE\":8,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.national")
         + "},{\"SERVER_VALUE\":9,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.private")
         + "},{\"SERVER_VALUE\":10,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.ermes")
         + "},{\"SERVER_VALUE\":14,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.internet_ip")
         + "},{\"SERVER_VALUE\":18,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_npi.wap_client_id")
         + "}]";
      return new JSONArray(SMPP_ADDRESS_NPI);
   }

   private JSONArray getSMPPAddressTon() {
      ADSResourceBundle resourceBundle = this.getResourceBundle();
      String SMPP_ADDRESS_TON = "[{\"SERVER_VALUE\":0,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_ton.unknown")
         + "},{\"SERVER_VALUE\":1,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_ton.international")
         + "},{\"SERVER_VALUE\":2,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_ton.national")
         + "},{\"SERVER_VALUE\":3,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_ton.network_specific")
         + "},{\"SERVER_VALUE\":4,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_ton.subscriber_number")
         + "},{\"SERVER_VALUE\":5,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_ton.alphanumeric")
         + "},{\"SERVER_VALUE\":6,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.address_ton.abbreviated")
         + "}]";
      return new JSONArray(SMPP_ADDRESS_TON);
   }

   private ADSResourceBundle getResourceBundle() {
      ADSResourceBundle resourceBundle = rb;

      try {
         resourceBundle = I18N.getInstance().getBundle(UserHandler.getUserId());
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return resourceBundle;
   }

   private JSONArray getBindTypes() {
      ADSResourceBundle resourceBundle = this.getResourceBundle();
      String ESME_BIND_TYPE = "[{\"SERVER_VALUE\":Bind Transmitter,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.bind_transmitter")
         + "},{\"SERVER_VALUE\":Bind Tranceiver,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.smshandler.smpp.bind_transceiver")
         + "}]";
      return new JSONArray(ESME_BIND_TYPE);
   }

   private JSONArray getResponseType() {
      ADSResourceBundle resourceBundle = this.getResourceBundle();
      String RESPONSE_TYPE = "[{\"SERVER_VALUE\":Success,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.common.status.success")
         + "},{\"SERVER_VALUE\":Failure,\"CLIENT_VALUE\":"
         + resourceBundle.getString("ads.common.status.failure")
         + "}]";
      return new JSONArray(RESPONSE_TYPE);
   }

   @Override
   public void setSMSServerSettings(JSONObject smsSettings) throws Exception {
      try {
         Long providerId = smsSettings.getLong("PROVIDER_ID");
         if (!smsSettings.isNull("API_SETTINGS")) {
            JSONObject jsonObj = smsSettings.getJSONObject("API_SETTINGS");
            if (!jsonObj.isNull("API_TYPE")) {
               String apiType = jsonObj.optString("API_TYPE", null);
               Criteria c = new Criteria(Column.getColumn("ADSSMSAPISettings", "PROVIDER_ID"), providerId, 0);
               c = c.and(new Criteria(Column.getColumn("ADSSMSAPISettings", "API_TYPE"), apiType, 0));
               DataObject obj = CommonUtil.getPersistence().get("ADSSMSAPISettings", c);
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
                     r.set("IS_SELECTED", Boolean.FALSE);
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

            DownTimeAlarm.storeConfig();
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in setSMSSettings :", (Throwable)var10);
      }
   }

   public static void updateAuditDetails(HttpServletRequest request, JSONObject auditDetails) {
      try {
         AuditInterface configAuditClass = ADSObjectBuilder.getInstance().getAuditImpl();
         configAuditClass.updateAuditDetails("SMS", request, auditDetails);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   protected static void removeCustomSMSParameterField(JSONObject inputParam) {
      if (CommonUtil.getProductParamBooleanValue(CommonUtil.getProductId(), "HIDE_SMS_URL_PARAMETERS")) {
         String urlParameters = inputParam.optString("URL_PARAMETERS");
         if (urlParameters != null && !urlParameters.isEmpty()) {
            inputParam.put("URL_PARAMETERS", "");
         }
      }
   }

   public static String getClassToInvoke(JSONObject smsSettings) {
      String classToInvoke = null;

      try {
         String selectedProvider = smsSettings.optString("SELECTED_PROVIDER", null);
         JSONArray providers = smsSettings.getJSONArray("PROVIDERS");

         for (int i = 0; i < providers.length(); i++) {
            JSONObject provider = providers.getJSONObject(i);
            if (selectedProvider.equals(provider.optString("PROVIDER_NAME", null))) {
               classToInvoke = provider.optString("CLASS_NAME").trim();
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getClassToInvoke", (Throwable)var6);
      }

      return classToInvoke;
   }

   public static Properties getProvierProps(JSONObject smsSettings) {
      Properties providerProps = new Properties();

      try {
         JSONObject apiSettings = smsSettings.optJSONObject("API_SETTINGS", new JSONObject());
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
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getProviderProps", (Throwable)var6);
      }

      return providerProps;
   }

   static {
      try {
         rb = I18N.getInstance().getBundle();
         smppTimeOut = "[{\"SERVER_VALUE\":5,\"CLIENT_VALUE\":\""
            + rb.getString("ads.smshandler.smpp_timeout.5mins")
            + "\"},{\"SERVER_VALUE\":10,\"CLIENT_VALUE\":\""
            + rb.getString("ads.smshandler.smpp_timeout.10mins")
            + "\"},{\"SERVER_VALUE\":15,\"CLIENT_VALUE\":\""
            + rb.getString("ads.smshandler.smpp_timeout.15mins")
            + "\"},{\"SERVER_VALUE\":20,\"CLIENT_VALUE\":\""
            + rb.getString("ads.smshandler.smpp_timeout.20mins")
            + "\"},{\"SERVER_VALUE\":25,\"CLIENT_VALUE\":\""
            + rb.getString("ads.smshandler.smpp_timeout.25mins")
            + "\"}]";
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception in Static method", (Throwable)var1);
      }
   }
}
