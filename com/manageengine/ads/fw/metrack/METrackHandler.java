package com.manageengine.ads.fw.metrack;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.authentication.AuthConfigHandler;
import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.captcha.CaptchaHandler;
import com.manageengine.ads.fw.db.backup.AutoBackupHandler;
import com.manageengine.ads.fw.db.restore.RestoreDBHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.feedback.FeedbackUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.iprestriction.IPRestrictionFilter;
import com.manageengine.ads.fw.logforward.LogForwardConfigHandler;
import com.manageengine.ads.fw.onpremise.filetamperdetection.FileTamperDetectionHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.notifications.pushnotification.PushNotificationHandler;
import com.manageengine.ads.fw.onpremise.securityhardening.SecurityHardeningHandler;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.roboupdate.RoboUpdateHandler;
import com.manageengine.ads.fw.sms.SMSHandler;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.sso.ntlm.NTLMSSOUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.sql.Connection;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class METrackHandler {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject getFeaturesData() {
      JSONObject details = new JSONObject();

      try {
         JSONObject captchaSettings = CaptchaHandler.getLogonCaptchaSettings();
         details.put("IS_NTLM_ENABLED", NTLMSSOUtil.getMETrackDetails());
         if (CommonUtil.getProductTagName().equalsIgnoreCase("AD360")) {
            details.put("AUTO_BACKUP", AutoBackupHandler.getMETrackDetails());
            details.put("SMARTCARD_CONFIG", SmartCardHandler.getSmartCardAuditData());
            details.put("API_EXPOSE", FeatureUtil.getAllFeatureAudit("API_EXPOSE"));
         } else {
            details.put("IS_SMART_CARD_ENABLED", SmartCardHandler.isSmartCardEnabled());
            details.put("IS_AUTO_BACKUP_ENABLED", AutoBackupHandler.getSchedulerSettings().optBoolean("ENABLE_BACKUP", false));
         }

         details.put("IS_AUTO_UPDATE_ENABLED", RoboUpdateHandler.getSchedulerSettings().optBoolean("ENABLE_UPDATE", false));
         details.put("IS_HA_ENABLED", HAHandler.isHAEnabled());
         details.put("IS_IP_RESTRICTION_ENABLED", IPRestrictionFilter.isEnabled());
         details.put(
            "IS_LOGIN_CAPTCHA_ENABLED",
            captchaSettings.has("SHOW_LOGIN_CAPTCHA")
               && new JSONObject(captchaSettings.optString("SHOW_LOGIN_CAPTCHA", new JSONObject().toString()))
                  .optString("PARAM_VALUE", null)
                  .equalsIgnoreCase("true")
         );
         details.put("IS_BLOCK_USER_ENABLED", AuthConfigHandler.getBlockUserSettings().optBoolean("IS_ENABLED"));
         details.put("FEEDBACK_STATUS", FeedbackUtil.getFeedbackTrackingStatus());
         details.put("LOG_FORWARDER", LogForwardConfigHandler.getTrackingAudit());
         details.put("SAML_AUTHENTICATION", SAMLIDPAuthHandler.getMETrackDetails());
         if (ADSTwoFactorHandler.isTwoFactorAuthEnabled()) {
            details.put("IS_TFA_ENABLED", true);
            details.put("TFA_ENROLLED_USERS_COUNT", ADSTwoFactorHandler.getTFAEnabledUsersCount());
            details.put("TFA_ENABLED_MODES", ADSTwoFactorHandler.getTFAEnabledModes());
            details.put("SMS_PROVIDER", SMSHandler.getSMSSettings().optString("SELECTED_PROVIDER", "NA"));
         } else {
            details.put("IS_TFA_ENABLED", false);
            details.put("TFA_ENROLLED_USERS_COUNT", 0);
            details.put("TFA_ENABLED_MODES", "NA");
            details.put("SMS_PROVIDER", "NA");
         }

         details.put("LOAD_BALANCING", getLoadBalancingMETrackAudit());
         details.put("SECURITY_HARDENING", SecurityHardeningHandler.getMETrackAudit());
         details.put("PUSH_NOTIFICATION", PushNotificationHandler.getMETrackAudit());
         details.put("DB_RESTORE", RestoreDBHandler.getMETrackAudit());
         details.put("PRODUCT_FILE_TAMPER_DETECTION", FileTamperDetectionHandler.getMETrackAudit());
      } catch (Exception var2) {
         out.log(Level.INFO, "Error While fetching features details ", (Throwable)var2);
      }

      return details;
   }

   public static String getLoadBalancingMETrackAudit() {
      JSONObject data = new JSONObject();

      try {
         data.put("IS_LOADBALANCING_ENABLED", FeatureUtil.isFeatureConfigured("LOAD_BALANCING"));
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            data.put("LOAD_BALANCING_NODES", ClusterUtil.getAllNodeDetails().size());
            data.put("DB_NAME", RelationalAPI.getInstance().getDBAdapter().getDBType());
            data.put("IS_BUNDLED_DB", ClusterUtil.isBundledDB());
            data.put("SCHEDULER_NODE_NAME", ClusterUtil.getSchedulerNode());
         } else {
            data.put("LOAD_BALANCING_NODES", "NA");
            data.put("DB_NAME", "NA");
            data.put("IS_BUNDLED_DB", "NA");
            data.put("SCHEDULER_NODE_NAME", "NA");
         }
      } catch (Exception var2) {
         out.log(Level.INFO, "", (Throwable)var2);
      }

      return data.toString();
   }

   public static JSONObject getProductData() {
      JSONObject details = new JSONObject();

      try {
         details.put("DB_NAME", PersistenceInitializer.getConfigurationValue("DBName"));
         details.put("LAST_LOGON_TIME", getLastLoginTimeStamp());
         details.put("VERSION", CommonUtil.getProductVerion());
         details.put("BUILD_NO", CommonUtil.getBuildNumber());
         details.put("JRE_VERSION", System.getProperty("java.version"));
         details.put("HTTPS", SSLHandler.isSSLEnabled());
      } catch (Exception var2) {
         out.log(Level.INFO, "Error While fetching Product details");
      }

      return details;
   }

   public static String getLastLoginTimeStamp() {
      String ts = "NA";
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaAccSession"));
         sq.addSelectColumn(Column.getColumn("AaaAccSession", "OPENTIME"));
         sq.addSortColumn(new SortColumn(Column.getColumn("AaaAccSession", "OPENTIME"), false));
         sq.setRange(new Range(1, 1));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);
         if (dataSet.next()) {
            Date date = new Date(dataSet.getAsLong("OPENTIME"));
            DateFormat format = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
            format.setTimeZone(TimeZone.getTimeZone("Etc/UTC"));
            ts = format.format(date);
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception occurred while getting logon timestamp of user.");
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return ts;
   }

   public static JSONObject getTechnicianCountData() {
      JSONObject technicianDetails = new JSONObject();

      try {
         SelectQuery select = new SelectQueryImpl(Table.getTable("AAALOGIN"));
         int noOfTechnicians = DBUtil.getQueryResultCount(select);
         technicianDetails.put("NO_OF_TECHNICIANS", String.valueOf(noOfTechnicians));
      } catch (Exception var3) {
         out.log(Level.INFO, var3.getMessage());
      }

      return technicianDetails;
   }

   public static Properties getProxySettings() {
      JSONObject proxy = ProxyHandler.getProxySettings();
      Properties proxySettings = null;

      try {
         if (proxy != null) {
            proxySettings = new Properties();
            proxySettings.put("host", proxy.get("SERVER_NAME"));
            proxySettings.put("port", proxy.get("PORT"));
            proxySettings.put("username", proxy.optString("USER_NAME"));
            proxySettings.put("password", proxy.optString("PASSWORD"));
         }
      } catch (Exception var3) {
         out.log(Level.INFO, var3.getMessage());
      }

      return proxySettings;
   }
}
