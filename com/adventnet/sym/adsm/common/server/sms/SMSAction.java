package com.adventnet.sym.adsm.common.server.sms;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SMSAction {
   private static Logger logger = Logger.getLogger(SMSAction.class.getName());

   public static String sendSMS(String mobileNo, String msg) {
      return sendSMS(new String[]{mobileNo}, msg, false, null);
   }

   public static String sendSMS(String mobileNo, String msg, Boolean isOTP) {
      return sendSMS(new String[]{mobileNo}, msg, isOTP, null);
   }

   public static String sendSMS(String[] mobileNos, String msg) {
      return sendSMS(mobileNos, msg, false, null);
   }

   public static String sendSMS(String[] mobileNos, String msg, Boolean isOTP, JSONObject smsSettings) {
      String statusMessage = "";
      new HashMap();

      try {
         if (smsSettings == null) {
            smsSettings = ServerUtil.getSMSSettings();
         }

         if (!smsSettings.isNull("SELECTED_PROVIDER")) {
            String selectedProvider = smsSettings.optString("SELECTED_PROVIDER", null);
            JSONObject accDetails = smsSettings.getJSONObject("SMS_ACCOUNT");
            if (!isCreditAvailable(selectedProvider, msg, accDetails)) {
               return "adssp.sms_gateway.common.no_credit_left";
            }

            com.manageengine.ads.fw.sms.SMSProvider providerClass = null;
            Class classToInvoke = null;
            JSONArray providers = smsSettings.getJSONArray("PROVIDERS");

            for (int i = 0; i < providers.length(); i++) {
               JSONObject provider = providers.getJSONObject(i);
               if (selectedProvider.equals(provider.optString("PROVIDER_NAME", null))) {
                  classToInvoke = Class.forName(provider.optString("CLASS_NAME", null).trim());
               }
            }

            Properties providerProps = new Properties();
            JSONArray apiSettings = smsSettings.getJSONArray("API_SETTINGS");

            for (int ix = 0; ix < apiSettings.length(); ix++) {
               JSONObject setting = apiSettings.getJSONObject(ix);
               Iterator keys = setting.keys();

               while (keys.hasNext()) {
                  String key = (String)keys.next();
                  Object val = setting.get(key);
                  providerProps.put(key, val != null ? val : "");
               }
            }

            Properties proxySettings = ServerUtil.getProxySettings();
            if (!proxySettings.isEmpty()) {
               providerProps.put("PROXY_SETTINGS", proxySettings);
            }

            Properties msgProps = new Properties();
            msgProps.put("NUMBERS", mobileNos);
            msgProps.put("MESSAGE", msg);
            msgProps.put("IS_OTP", isOTP);
            HashMap prop = sendSMS(classToInvoke, providerProps, msgProps);
            statusMessage = (String)prop.get("statusMessage");
            boolean isMsgSent = (Boolean)prop.get("isMsgSent");
            if (isMsgSent) {
               setSMSSentCount(selectedProvider, msg, accDetails);
            }
         } else {
            statusMessage = "adssp.sms_gateway.common.no_provider_configured";
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return statusMessage;
   }

   public static HashMap sendSMS(Class classToInvoke, Properties providerProps, Properties msgProps) {
      HashMap prop = new HashMap();
      Boolean isMsgSent = true;
      String statusMessage = "";

      try {
         com.manageengine.ads.fw.sms.SMSProvider providerClass = (com.manageengine.ads.fw.sms.SMSProvider)classToInvoke.newInstance();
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
         var12.printStackTrace();
      }

      prop.put("isMsgSent", isMsgSent);
      prop.put("statusMessage", statusMessage);
      return prop;
   }

   private static boolean isCreditAvailable(String providerName, String message, JSONObject accDetails) throws Exception {
      try {
         Long noOfSMSSent = Long.parseLong(accDetails.optString("NO_OF_SMS_SENT", null));
         String licensedProvider = CommonUtil.getLicenseProperty("SMSGateway", "ProviderName");
         if (providerName.equals(licensedProvider)) {
            Long noOfSMSPurchased = Long.parseLong(CommonUtil.getLicenseProperty("SMSGateway", "NumberOfSMS"));
            Long balanceLeft = noOfSMSPurchased - noOfSMSSent;
            if (balanceLeft <= 0L) {
               return false;
            }
         }

         return true;
      } catch (Exception var7) {
         var7.printStackTrace();
         return false;
      }
   }

   private static void setSMSSentCount(String providerName, String message, JSONObject accDetails) {
      try {
         Long noOfSMSSent = Long.parseLong(accDetails.optString("NO_OF_SMS_SENT", null));
         String licensedProvider = CommonUtil.getLicenseProperty("SMSGateway", "ProviderName");
         if (providerName.equals(licensedProvider)) {
            int concatCount = StrUtil.stringSplitCount(message, 63);
            noOfSMSSent = noOfSMSSent + concatCount;
            ServerUtil.setSMSSentCount(providerName, noOfSMSSent);
            accDetails.put("NO_OF_SMS_SENT", noOfSMSSent.toString());
            AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            String notifyAdmin = accDetails.optString("NOTIFY_ADMIN", null);
            String threshold = accDetails.optString("ACCOUNT_THRESHOLD", null);
            String adminMailId = accDetails.optString("EMAIL_ID", null);
            Long noOfSMSPurchased = Long.parseLong(CommonUtil.getLicenseProperty("SMSGateway", "NumberOfSMS"));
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
                  logger.log(Level.SEVERE, "Exception in setSMSSentCount", (Throwable)var15);
               }
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }
   }
}
