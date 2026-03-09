package com.manageengine.adssp.server.metrack;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.logforward.LogForwardHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.util.BonitasUpload;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.admin.ConnectionHandler;
import com.manageengine.adssp.server.admin.SDPCloudHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentConstants;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.me.tools.zcutil.METrack;
import com.me.tools.zcutil.ZCUtil;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.Vector;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class METrackHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static METrackHandler handler = null;
   private DataObject dataObj = null;

   private METrackHandler() {
      this.getURLs();
   }

   public static METrackHandler getInstance() {
      if (handler == null) {
         synchronized (METrackHandler.class) {
            handler = new METrackHandler();
         }
      }

      return handler;
   }

   public static Properties getProxySettings() {
      Properties MEProxyProp = new Properties();

      try {
         JSONObject proxyProp = ConnectionHandler.getProxySettings();
         if (proxyProp != null && proxyProp.length() > 0) {
            MEProxyProp.setProperty("host", proxyProp.optString("SERVER_NAME"));
            MEProxyProp.setProperty("username", proxyProp.optString("USER_NAME"));
            MEProxyProp.setProperty("port", proxyProp.optString("PORT"));
            MEProxyProp.setProperty("password", proxyProp.optString("PASSWORD"));
         }
      } catch (Exception var2) {
         out.log(Level.INFO, var2.getMessage());
      }

      return MEProxyProp;
   }

   public static Long getUrlCount(String url) {
      Long count = 0L;

      try {
         Criteria criteria = new Criteria(Column.getColumn("METrackURL", "URL"), url, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("METrackURL", criteria);
         count = (Long)obj.getFirstValue("METrackURL", "NO_OF_CLICKS");
      } catch (Exception var4) {
         out.log(Level.INFO, var4.getMessage());
      }

      return count;
   }

   public static void changeSchedulerStatus(long scheduleId, boolean status) {
      try {
         Criteria c = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("Scheduled_Task", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("Scheduled_Task");
            r.set("ADMIN_STATUS", status ? 3 : 4);
            obj.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(obj);
            out.log(Level.INFO, "Scheduler Disabled for " + scheduleId);
            new Thread(() -> {
               toggleMETrackSchedule(status);
            }).start();
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception occurred while changing scheduler status : " + scheduleId + " with exception : " + var6);
      }
   }

   private static synchronized void toggleMETrackSchedule(boolean status) {
      if (status) {
         METrack.enable();
      } else {
         METrack.disable();
      }
   }

   public static int getCount(String[] key, String[] value, String tableName) {
      int count = 0;
      RelationalAPI relationalAPI = null;
      Connection connect = null;
      Statement stmt = null;
      ResultSet rsltSet = null;
      DataSet dataSet = null;

      try {
         relationalAPI = RelationalAPI.getInstance();
         connect = relationalAPI.getConnection();
         stmt = connect.createStatement();
         rsltSet = null;
         String lookUpTableName = null;
         Criteria crit = new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), tableName, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPMETATABLE", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPMETATABLE");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               lookUpTableName = (String)r.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  StringBuffer cntQuery = new StringBuffer("SELECT count(*) FROM ").append(lookUpTableName);

                  for (int i = 0; i < key.length; i++) {
                     if (i == 0) {
                        cntQuery.append(" WHERE ");
                     } else {
                        cntQuery.append(" AND ");
                     }

                     cntQuery.append(key[i]);
                     cntQuery.append("= '");
                     cntQuery.append(value[i]);
                     cntQuery.append("' ");
                  }

                  rsltSet = QueryUtil.executeQuery("Getting count from tables", stmt, cntQuery.toString());

                  while (rsltSet.next()) {
                     count += Integer.parseInt(rsltSet.getString(1));
                  }
               }
            }
         }

         lookUpTableName = new String(tableName);
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(lookUpTableName));
         Column col = Column.getColumn(null, "*").count();
         sq.addSelectColumn(col);
         Criteria criteria = null;

         for (int i = 0; i < key.length; i++) {
            if (i == 0) {
               criteria = new Criteria(Column.getColumn(lookUpTableName, key[i]), value[i], 0);
            } else {
               criteria = criteria.and(new Criteria(Column.getColumn(lookUpTableName, key[i]), value[i], 0));
            }
         }

         if (criteria != null) {
            sq.setCriteria(criteria);
         }

         dataSet = relationalAPI.executeQuery(sq, connect);

         while (dataSet.next()) {
            count += dataSet.getValue(1);
         }

         dataSet.close();
      } catch (Exception var36) {
         out.log(Level.INFO, var36.getMessage());
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var35) {
               var35.printStackTrace();
            }
         }

         if (rsltSet != null) {
            try {
               rsltSet.close();
            } catch (Exception var34) {
               var34.printStackTrace();
            }
         }

         if (stmt != null) {
            try {
               stmt.close();
            } catch (Exception var33) {
               var33.printStackTrace();
            }
         }

         if (connect != null) {
            try {
               connect.close();
            } catch (Exception var32) {
               var32.printStackTrace();
            }
         }
      }

      return count;
   }

   public static int getEnrolledUserCount(String[] key, String[] value, String tableName, String directoryName, boolean isEqual) {
      int count = 0;
      RelationalAPI relationalAPI = null;
      Connection connect = null;
      Statement stmt = null;
      ResultSet rsltSet = null;
      DataSet dataSet = null;

      try {
         relationalAPI = RelationalAPI.getInstance();
         connect = relationalAPI.getConnection();
         stmt = connect.createStatement();
         rsltSet = null;
         String lookUpTableName = null;
         Criteria crit = new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), tableName, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPMETATABLE", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPMETATABLE");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               lookUpTableName = (String)r.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  StringBuffer cntQuery = new StringBuffer("SELECT count(*) FROM ").append(lookUpTableName);
                  cntQuery.append(" INNER JOIN aaaLogin ON ").append(tableName).append(".user_login_id = aaaLogin.login_id");

                  for (int i = 0; i < key.length; i++) {
                     if (i == 0) {
                        cntQuery.append(" WHERE ");
                     } else {
                        cntQuery.append(" AND ");
                     }

                     cntQuery.append(key[i]);
                     cntQuery.append("= '");
                     cntQuery.append(value[i]);
                     cntQuery.append("' ");
                  }

                  cntQuery.append("AND aaaLogin.domainName").append(isEqual ? "=" : "!=").append("'" + directoryName + "'");
                  rsltSet = QueryUtil.executeQuery("Getting count from tables", stmt, cntQuery.toString());

                  while (rsltSet.next()) {
                     count += Integer.parseInt(rsltSet.getString(1));
                  }
               }
            }
         }

         lookUpTableName = new String(tableName);
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(lookUpTableName));
         Column col = Column.getColumn(lookUpTableName, "*").count();
         sq.addSelectColumn(col);
         sq.addJoin(new Join(tableName, "aaaLogin", new String[]{"USER_LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         Criteria criteria = null;

         for (int i = 0; i < key.length; i++) {
            if (i == 0) {
               criteria = new Criteria(Column.getColumn(lookUpTableName, key[i]), value[i], 0);
            } else {
               criteria = criteria.and(new Criteria(Column.getColumn(lookUpTableName, key[i]), value[i], 0));
            }
         }

         Criteria domainCriteria = new Criteria(Column.getColumn("aaaLogin", "DOMAINNAME"), directoryName, isEqual ? 0 : 1);
         criteria = criteria != null ? criteria.and(domainCriteria) : domainCriteria;
         if (criteria != null) {
            sq.setCriteria(criteria);
         }

         dataSet = relationalAPI.executeQuery(sq, connect);

         while (dataSet.next()) {
            count += dataSet.getValue(1);
         }

         dataSet.close();
      } catch (Exception var21) {
         out.log(Level.SEVERE, var21.getMessage());
      } finally {
         DBUtil.closeQuietly(connect, rsltSet, stmt);
         DBUtil.closeQuietly(null, dataSet);
      }

      return count;
   }

   public static int getTechnicianCount(String techPosition, boolean domainFlag) {
      DataSet dataset = null;
      Connection connection = null;

      int var11;
      try {
         Table table = new Table("ADMPUsersRoleMapping");
         SelectQueryImpl sq = new SelectQueryImpl(table);
         sq.addJoin(
            new Join(Table.getTable("ADMPUsersRoleMapping"), Table.getTable("ADMPRoles"), new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2)
         );
         sq.addJoin(new Join(Table.getTable("ADMPUsersRoleMapping"), Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         Column column = Column.getColumn(null, "*");
         sq.addSelectColumn(column.count());
         Criteria crit = new Criteria(new Column("ADMPRoles", "ADMP_ROLE_NAME"), techPosition, 0);
         int critFlag = domainFlag ? 1 : 0;
         crit = crit.and(new Criteria(new Column("AaaLogin", "DOMAINNAME"), "ADSelfService Plus Authentication", critFlag));
         sq.setCriteria(crit);
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         dataset = relApi.executeQuery(sq, connection);
         if (!dataset.next()) {
            return 0;
         }

         int count = (Integer)dataset.getValue(1);
         var11 = count;
      } catch (Exception var15) {
         var15.printStackTrace();
         return 0;
      } finally {
         DBUtil.closeQuietly(connection, dataset);
      }

      return var11;
   }

   public static void setGINAInstallCount(Properties pro) {
      pro.put("GINA_WINDOWS", LogonAgentInstallationHandler.getGINAInstallCount("*windows*"));
      pro.put("GINA_MAC", LogonAgentInstallationHandler.getGINAInstallCount("mac os x"));
      ArrayList list = LogonAgentConstants.LINUX_DISTROS;
      int linuxInstalledCount = 0;

      for (int index = 0; index < list.size(); index++) {
         linuxInstalledCount = (int)(linuxInstalledCount + LogonAgentInstallationHandler.getGINAInstallCount((String)list.get(index)));
      }

      pro.put("GINA_LINUX", linuxInstalledCount);
      pro.put("AGENT_INSTALLED_COUNT_WORKGROUP", LogonAgentInstallationHandler.getWorkgroupAgentInstallationCount());
   }

   public static void setUnrestrictSchedulerData(Properties pro) {
      String unrestrictData = "";

      try {
         DataObject dob = CommonUtil.getPersistence(new boolean[0]).get("SSPStaleAccountUnrestriction", (Criteria)null);
         Long flags = 0L;
         if (!dob.isEmpty()) {
            Iterator it = dob.getRows("SSPStaleAccountUnrestriction");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               flags = (Long)r.get("UNRESTRICTION_FLAGS");
               unrestrictData = unrestrictData + ((flags & 1L) != 0L && unrestrictData.indexOf("ACCOUNT_ENABLED") == -1 ? "ACCOUNT_ENABLED," : "");
               unrestrictData = unrestrictData + ((flags & 2L) != 0L && unrestrictData.indexOf("SMARTCARD_DISABLED") == -1 ? "SMARTCARD_DISABLED," : "");
               unrestrictData = unrestrictData + ((flags & 4L) != 0L && unrestrictData.indexOf("EXPIRATION_CHANGES") == -1 ? "EXPIRATION_CHANGES," : "");
               unrestrictData = unrestrictData + ((flags & 8L) != 0L && unrestrictData.indexOf("LOGGED_IN_CHANGES") == -1 ? "LOGGED_IN_CHANGES," : "");
            }
         } else {
            unrestrictData = "- ";
         }

         pro.put("AUTO_UNRESTRICT", unrestrictData.substring(0, unrestrictData.length() - 1));
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static Vector<Properties> getConfiguredIAMApps() {
      Vector<Properties> record = new Vector<>();
      Long uniqueId = System.currentTimeMillis();
      String configTable = "IDMFAppConfig";
      String samlConfigTable = "IDMFSamlConfigProps";
      String APP_CONFIG_ID = "APP_CONFIG_ID";
      String appTable = "IDMFApplications";
      String appPropsTable = "IDMFApplicationProps";
      String appConfigParamsTable = "IDMFAppConfigParams";
      String APP_ID = "APP_ID";
      String APP_NAME = "APP_NAME";
      String IS_CUSTOM_APP = "IS_CUSTOM_APP";
      String APPLICATION_NAME = "APPLICATION_NAME";
      Connection connection = null;
      DataSet ds = null;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(configTable));
         Criteria enabledAppCrit = new Criteria(Column.getColumn(configTable, "IS_ENABLED"), "true", 0);
         selectQuery.setCriteria(enabledAppCrit);
         selectQuery.addSelectColumn(Column.getColumn(configTable, APP_CONFIG_ID));
         selectQuery.addSelectColumn(Column.getColumn(configTable, APP_ID));
         selectQuery.addSelectColumn(Column.getColumn(configTable, APPLICATION_NAME));
         selectQuery.addSelectColumn(Column.getColumn(appTable, APP_NAME));
         selectQuery.addSelectColumn(Column.getColumn(appPropsTable, IS_CUSTOM_APP));
         selectQuery.addJoin(new Join(Table.getTable(configTable), Table.getTable(appTable), new String[]{APP_ID}, new String[]{APP_ID}, 1));
         selectQuery.addJoin(new Join(Table.getTable(configTable), Table.getTable(appPropsTable), new String[]{APP_ID}, new String[]{APP_ID}, 1));
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         JSONObject eachAppConfigDetails = new JSONObject();
         ds = relApi.executeQuery(selectQuery, connection);

         while (ds.next()) {
            String appName = (String)ds.getValue(APP_NAME);
            if ((Boolean)ds.getValue(IS_CUSTOM_APP)) {
               appName = (String)ds.getValue(APPLICATION_NAME) + " - Custom SAML App";
            }

            Long appConfigId = (Long)ds.getValue(APP_CONFIG_ID);
            Criteria configParamMatchCrit = new Criteria(Column.getColumn(appConfigParamsTable, APP_CONFIG_ID), appConfigId, 0);
            configParamMatchCrit = configParamMatchCrit.and(new Criteria(Column.getColumn(appConfigParamsTable, "PARAM_NAME"), "MODULES", 0));
            String modules = (String)DBUtil.getColumnValue(appConfigParamsTable, "PARAM_VALUE", configParamMatchCrit);
            if (!eachAppConfigDetails.has(appName)) {
               eachAppConfigDetails.put(appName, new JSONObject().put("COUNT", 1).put("MODULES", modules));
            } else {
               JSONObject eachConfig = eachAppConfigDetails.getJSONObject(appName);
               eachConfig.put("COUNT", eachConfig.getInt("COUNT") + 1);
               eachConfig.put("MODULES", eachConfig.optString("MODULES", null) + "," + modules);
            }
         }

         Iterator eachConfigIteration = eachAppConfigDetails.keys();

         while (eachConfigIteration.hasNext()) {
            String appNamex = (String)eachConfigIteration.next();
            Properties pro = new Properties();
            pro.put("UNIQUE_ID", uniqueId);
            pro.put("Entity", appNamex);
            pro.put("Countvalue", eachAppConfigDetails.getJSONObject(appNamex).optInt("COUNT", 0));
            String moduleId = eachAppConfigDetails.getJSONObject(appNamex).optString("MODULES", "");
            String moduleVal = "";
            String[] moduleIdBits = moduleId.split(",");

            for (int i = 0; i < moduleIdBits.length; i++) {
               String eachModuleId = moduleIdBits[i];
               Long moduleBit = Long.parseLong(eachModuleId);
               if ((moduleBit & 1L) == 1L) {
                  moduleVal = moduleVal + "SSO,";
               }

               if ((moduleBit & 2L) == 2L) {
                  moduleVal = moduleVal + "PASSWORD_SYNC,";
               }

               if ((moduleBit & 4L) == 4L) {
                  moduleVal = moduleVal + "SCIM,";
               }

               if ((moduleBit & 8L) == 8L) {
                  moduleVal = moduleVal + "OAUTH/OIDC,";
               }
            }

            moduleVal = moduleVal.substring(0, moduleVal.length() - 1);
            pro.put("MODULES", moduleVal);
            record.add(pro);
         }

         out.log(Level.INFO, "IAM App Data " + record);
      } catch (Exception var30) {
         out.log(Level.INFO, var30.getMessage());
      } finally {
         DBUtil.closeQuietly(connection, ds);
      }

      return record;
   }

   public static Vector<Properties> getConfiguredLocales() {
      Vector<Properties> record = new Vector<>();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("LocaleDetails");
         tableList.add("User_Locale");
         Long uniqueId = System.currentTimeMillis();
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableList, (Criteria)null);
         Iterator<Row> it = dO.getRows("LocaleDetails");

         while (it.hasNext()) {
            Row r = it.next();
            int localeCount = 0;
            Criteria c = new Criteria(Column.getColumn("User_Locale", "LOCALE_ID"), (Long)r.get("LOCALE_ID"), 0);

            for (Iterator<Row> uLocale = dO.getRows("User_Locale", c); uLocale.hasNext(); localeCount++) {
               uLocale.next();
            }

            if (localeCount > 0) {
               Properties pro = new Properties();
               pro.put("UNIQUE_ID", uniqueId);
               pro.put("Locale", (String)r.get("LOCALE_DISPLAY"));
               pro.put("Countvalue", localeCount);
               record.add(pro);
            }
         }

         out.log(Level.INFO, "Language Data " + record);
      } catch (Exception var9) {
         out.log(Level.INFO, var9.getMessage());
      }

      return record;
   }

   public static Vector rumAudit() {
      Logger logger = Logger.getLogger("ADSLogger");
      logger.log(Level.INFO, "rumAudit called");
      Vector<Properties> adsVec = new Vector<>();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         String productName = CommonUtil.getProductName();
         Long lastFailedPPM = null;
         if (RoboUpdateUtil.isPreviousUpgradeFailed(productName)) {
            JSONObject failedDetails = RoboUpdateUtil.getFailedUpdateDetails(productName);
            if (failedDetails.has("BUILD_NO")) {
               lastFailedPPM = failedDetails.getLong("BUILD_NO");
            }
         }

         Persistence per = CommonUtil.getPersistence(new boolean[0]);
         DataObject obj = per.get("ADSRUMAudit", (Criteria)null);
         DataObject obj1 = per.get("ADSProducts", (Criteria)null);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSRUMAudit");
            JSONObject license = LicenseManager.getLicenseDetails();
            JSONObject mail = MailHandler.getMailSettings();

            while (it.hasNext()) {
               Properties pro = new Properties();
               Row row = (Row)it.next();
               Long rumBuildNo = (Long)row.get("BUILD_NO");
               Row r1 = obj1.getRow("ADSProducts", new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), (Long)row.get("PRODUCT_ID"), 0));
               String rumProuductName = (String)r1.get("PRODUCT_NAME");
               pro.put("PRODUCT_NAME", rumProuductName);
               pro.put("VERSION", (String)row.get("VERSION"));
               pro.put("BUILD_NO", rumBuildNo);
               SimpleDateFormat dateFormat = new SimpleDateFormat("d MMMMM yyyy aaa HH:mm:ss");
               Date installedOn = new Date((Long)row.get("UPDATED_TIME"));
               pro.put("UPDATED_TIME", dateFormat.format(installedOn));
               pro.put("STATUS", row.get("STATUS"));
               pro.put("STATUS_MESSAGE", (String)row.get("STATUS_MESSAGE"));
               pro.put("CUSTOMER_EMAIL", license.has("LICENSE_MAIL_ID") ? license.optString("LICENSE_MAIL_ID", null) : "NA");
               pro.put("ADMIN_EMAIL", mail.has("ADMIN_MAIL_ID") ? mail.optString("ADMIN_MAIL_ID", null) : "NA");
               if (lastFailedPPM != null
                  && rumBuildNo.compareTo(lastFailedPPM) == 0
                  && productName.equalsIgnoreCase(rumProuductName)
                  && !BonitasUpload.isLogsUploaded(rumBuildNo)) {
                  String fromAddress = rb.getString("adssp.tab.talkback.text.mailid");
                  String toAddress = rb.getString("adssp.tab.talkback.text.mailid");
                  if (pro.getProperty("CUSTOMER_EMAIL") != "NA") {
                     fromAddress = pro.getProperty("CUSTOMER_EMAIL");
                  } else if (pro.getProperty("ADMIN_EMAIL") != "NA") {
                     fromAddress = pro.getProperty("ADMIN_EMAIL");
                  }

                  String failedBuildNo = row.get("BUILD_NO").toString();
                  Boolean informCustomer = false;
                  String messageContent = "PPM Migration has been failed for the Customer - " + new ZCUtil().getCreatorId();
                  String logURL = BonitasUpload.uploadAndGetBonitasURL(fromAddress, toAddress, messageContent, informCustomer, failedBuildNo);
                  pro.put("LOGS_URL", logURL != null ? logURL : "NA");
               }

               adsVec.add(pro);
            }

            out.log(Level.INFO, "RUM App Data " + adsVec);
         }
      } catch (Exception var24) {
         var24.printStackTrace();
         logger.log(Level.INFO, "error in rumAudit()");
      }

      return adsVec;
   }

   public static String getSecAttributes() {
      String secondaryAttributes = "";

      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPSecondaryAttributes", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Iterator iterator = dataObj.getRows("SSPSecondaryAttributes");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               if (!secondaryAttributes.equalsIgnoreCase("")) {
                  secondaryAttributes = secondaryAttributes + ",";
               }

               secondaryAttributes = secondaryAttributes + (String)row.get("ATTRIBUTE_NAME");
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return secondaryAttributes;
   }

   public static void setMultiFactorAuthenticators(Properties pro) {
      try {
         JSONObject meTrackKeyValueMapping = new JSONObject();
         meTrackKeyValueMapping.put("SecurityQA", "SECURITY_QA_AUTH");
         meTrackKeyValueMapping.put("Mail Authentication", "VERIFICATION_CODE");
         meTrackKeyValueMapping.put("Mobile Authenticator", "ENABLE_MOBILE_AUTH");
         meTrackKeyValueMapping.put("Duo Authenticator", "DUO_WEB");
         meTrackKeyValueMapping.put("RSA", "RSA");
         meTrackKeyValueMapping.put("RADIUS", "RADIUS");
         meTrackKeyValueMapping.put("PUSH_NOTIFICATION_AUTH", "PUSH_NOTIFICATION_AUTH");
         meTrackKeyValueMapping.put("FINGER_PRINT_AUTH", "FINGER_PRINT_AUTH");
         meTrackKeyValueMapping.put("QR_CODE_AUTH", "QR_CODE_AUTH");
         meTrackKeyValueMapping.put("TOTP_AUTH", "TOTP_AUTH");
         meTrackKeyValueMapping.put("SAML_IDP_AUTH", "SAML_IDP_AUTH");
         meTrackKeyValueMapping.put("ADSecurityQA", "AD_SECURITY_QUESTION");
         meTrackKeyValueMapping.put("VerifyCodeSMS", "SMS_AUTH");
         meTrackKeyValueMapping.put("MSAuthenticator", "MS_AUTH");
         meTrackKeyValueMapping.put("YUBIKEY_AUTHENTICATOR", "YUBIKEY_AUTH");
         JSONArray authenticatorsData = DBUtil.getTableData("SSPAuthenticators", null, Arrays.asList("AUTHENTICATOR_ID", "AUTHENTICATOR_NAME"));
         Long technicianPolicyId = PolicyHandler.getTechnicianPolicyID();

         for (int index = 0; index < authenticatorsData.length(); index++) {
            JSONObject eachAuthenticatorRow = authenticatorsData.getJSONObject(index);
            String authenticaorName = eachAuthenticatorRow.optString("AUTHENTICATOR_NAME", null);
            String authenticaorID = eachAuthenticatorRow.optString("AUTHENTICATOR_ID", null);
            Criteria authConfigEnabledCrit = new Criteria(Column.getColumn("SSPEnrollmentSettings", "IS_ENABLED"), true, 0);
            authConfigEnabledCrit = authConfigEnabledCrit.and(
               new Criteria(Column.getColumn("SSPEnrollmentSettings", "AUTHENTICATOR_ID"), Long.valueOf(authenticaorID), 0)
            );
            authConfigEnabledCrit = authConfigEnabledCrit.and(
               new Criteria(Column.getColumn("SSPEnrollmentSettings", "POLICY_ID"), technicianPolicyId, 1, false)
            );
            pro.put(meTrackKeyValueMapping.optString(authenticaorName, null), DBUtil.getRowsCount("SSPEnrollmentSettings", authConfigEnabledCrit));
         }
      } catch (Exception var9) {
         out.log(Level.INFO, var9.getMessage());
      }
   }

   public void update() {
      try {
         CommonUtil.getPersistence(new boolean[0]).update(this.dataObj);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   private void getURLs() {
      try {
         this.dataObj = CommonUtil.getPersistence(new boolean[0]).get("METrackURL", (Criteria)null);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void updateClicks(HttpServletRequest servletrequest) {
      String url = servletrequest.getRequestURI() + "?" + servletrequest.getQueryString();
      url = url.substring(1);

      try {
         Iterator rows = this.dataObj.getRows("METrackURL");
         Row matchRow = null;

         while (rows.hasNext()) {
            Row r = (Row)rows.next();
            String s = (String)r.get("URL");
            if (url.startsWith(s)) {
               Long val = (Long)r.get("NO_OF_CLICKS");
               r.set("NO_OF_CLICKS", val + 1L);
               this.dataObj.updateRow(r);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).update(this.dataObj);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void setCertificateToolDetails(Properties pro) {
      try {
         pro.put(
            "CERTIFICATE_APPLIED",
            getUrlCount("ServletAPI/admin/SSLTool/addNewCertificate") + getUrlCount("ServletAPI/admin/SSLTool/applySelfSignedCertificate")
         );
         pro.put("CERTIFICATE_GENERATED", getUrlCount("ServletAPI/admin/SSLTool/generateCSR"));
      } catch (Exception var2) {
         out.log(Level.INFO, var2.getMessage());
      }
   }

   public static void setLangCustomizationDetails(Properties pro) {
      try {
         pro.put("LAN_CUS_REPLACED_COUNT", getUrlCount("ServletAPI/admin/LangCustomization/bulkModify"));
         pro.put("LAN_CUS_MODIFIED_COUNT", getUrlCount("ServletAPI/admin/LangCustomization/modify"));
      } catch (Exception var2) {
         out.log(Level.INFO, var2.getMessage());
      }
   }

   public static void setEmbeddingFeatureDetails(Properties pro) {
      try {
         pro.put("EMBED_DASHBOARD", DBUtil.getRowsCount("ADSEmbedDashboardDetails", null));
         JSONObject embededWidgetCountDetails = new JSONObject();
         JSONArray allWidgetConfigurationsArray = DBUtil.getTableData("ADSEmbedWidgetDetails", (Criteria)null, Arrays.asList("CONTAINER_NAME"));
         int widgetConfigArrSize = allWidgetConfigurationsArray.length();

         for (int index = 0; index < widgetConfigArrSize; index++) {
            JSONObject eachWidgetConfig = allWidgetConfigurationsArray.getJSONObject(index);
            String containerName = eachWidgetConfig.optString("CONTAINER_NAME", null);
            int increasedCount = embededWidgetCountDetails.optInt(containerName, 0) + 1;
            embededWidgetCountDetails.put(containerName, increasedCount);
         }

         if (embededWidgetCountDetails.length() > 0) {
            pro.put("EMBED_WIDGET", embededWidgetCountDetails.toString());
         }
      } catch (Exception var8) {
         out.log(Level.INFO, var8.getMessage());
      }
   }

   public static void setMobileSettingsDetails(Properties pro) {
      try {
         JSONArray mobileAppSettingsArr = DBUtil.getTableData(
            "SSPMobileAppSettings", (Criteria)null, Arrays.asList("HOME_VIEW_PROPERTIES", "MOBILE_AUTO_LOGIN", "RESTRICT_MOBILE_ACCESS")
         );
         if (mobileAppSettingsArr != null && mobileAppSettingsArr.length() > 0) {
            JSONObject mobileAppSettings = mobileAppSettingsArr.getJSONObject(0);
            pro.put("MOBILE_AUTO_LOGIN", mobileAppSettings.optBoolean("MOBILE_AUTO_LOGIN"));
            String mobileAccessRestriction = "";
            int mobileAccess = mobileAppSettings.optInt("RESTRICT_MOBILE_ACCESS");
            if ((mobileAccess & 1) == 1L) {
               mobileAccessRestriction = mobileAccessRestriction + "MobileWebapp,";
            }

            if ((mobileAccess & 2) == 2L) {
               mobileAccessRestriction = mobileAccessRestriction + "MobileNativeApp";
            }

            if (!"".equalsIgnoreCase(mobileAccessRestriction)) {
               pro.put("RESTRICT_MOBILE_ACCESS", mobileAccessRestriction);
            }

            JSONObject featureEnabledDetails = new JSONObject();
            JSONArray mobileFeatures = new JSONArray(mobileAppSettings.optString("HOME_VIEW_PROPERTIES", null));
            int mobileFeaturesCount = mobileFeatures.length();

            for (int featureIndex = 0; featureIndex < mobileFeaturesCount; featureIndex++) {
               JSONObject eachFeature = mobileFeatures.getJSONObject(featureIndex);
               featureEnabledDetails.put(eachFeature.optString("ACTION", null), eachFeature.optBoolean("ENABLED_STATUS"));
            }

            if (featureEnabledDetails.length() > 0) {
               pro.put("MOBILE_CUSTOMIZATION", featureEnabledDetails);
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, var10.getMessage());
      }
   }

   public static void setIntegratedMEProducts(Properties pro) {
      try {
         Long productID = CommonUtil.getProductId("ManageEngine ADManager Plus");
         Criteria isIntegratedCrit = new Criteria(Column.getColumn("ADSProductDetails", "IS_INTEGRATED"), true, 0);
         Criteria crit = isIntegratedCrit.and(new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productID, 0));
         pro.put("ADMP_INTEGRATED", DBUtil.isRowExist("ADSProductDetails", crit));
         productID = CommonUtil.getProductId("ManageEngine ServiceDesk Plus");
         crit = isIntegratedCrit.and(new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productID, 0));
         pro.put("SDP_INTEGRATED", DBUtil.isRowExist("ADSProductDetails", crit));
         pro.put("SDP_OD_INTEGRATED", SDPCloudHandler.isSDPCloudIntegrated());
      } catch (Exception var4) {
         out.log(Level.INFO, var4.getMessage());
      }
   }

   public static void setLogForwarderDetails(Properties pro) {
      String[] logForwarders = new String[]{"splunk", "syslog"};
      JSONObject logForwarderDetails = new JSONObject();

      try {
         List logForwardersList = Arrays.asList(logForwarders);
         JSONArray allLogForwarders = LogForwardHandler.getInstance().getAllConfigs();
         int noOfLogFowarders = allLogForwarders.length();

         for (int index = 0; index < noOfLogFowarders; index++) {
            JSONObject eachLogForwarder = allLogForwarders.getJSONObject(index);
            String logforwarderType = eachLogForwarder.optString("TYPE", null);
            if (logForwardersList.contains(logforwarderType)) {
               logForwarderDetails.put(logforwarderType, eachLogForwarder.optBoolean("IS_ENABLED"));
            }
         }

         if (logForwarderDetails.length() > 0) {
            pro.put("LOG_FORWARDER", logForwarderDetails.toString());
         }
      } catch (Exception var9) {
         out.log(Level.INFO, var9.getMessage());
      }
   }

   public static String getIDPSamlAuthName() {
      String samlProviderName = "";

      try {
         List builtInAuths = Arrays.asList("Okta", "Onelogin", "ADFS", "LINE WORKS");
         JSONObject SAMLConfigurations = SAMLIDPAuthHandler.getSAMLConfigurations("LOGIN_AUTH");
         Iterator it = SAMLConfigurations.keys();

         while (it.hasNext()) {
            String SAMLConfigId = it.next().toString();
            JSONObject samlConfig = SAMLConfigurations.getJSONObject(SAMLConfigId);
            String samlAuthName = samlConfig.optString("IDP_AUTHENTICATOR", null);
            if (!builtInAuths.contains(samlAuthName)) {
               samlAuthName = "Custom App - " + samlConfig.optString("IDP_PROVIDER_NAME");
            }

            samlProviderName = samlProviderName + samlAuthName + ",";
         }

         if (samlProviderName.length() > 0) {
            samlProviderName = samlProviderName.substring(0, samlProviderName.length() - 1);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return samlProviderName;
   }

   public static void setGINAMode(Properties pro) {
      JSONObject columnValues = DBUtil.getColumnsValue("SSPASCustomValues", new String[]{"SHOW_ADSSP_TILE", "SHOW_ADSSP_LINK"}, (Criteria)null);
      if (columnValues != null) {
         if (columnValues.optBoolean("SHOW_ADSSP_LINK") && columnValues.optBoolean("SHOW_ADSSP_TILE")) {
            pro.put("GINA_LINK_TILE_MODE", "BOTH");
         } else if (columnValues.optBoolean("SHOW_ADSSP_LINK")) {
            pro.put("GINA_LINK_TILE_MODE", "LINK");
         } else if (columnValues.optBoolean("SHOW_ADSSP_TILE")) {
            pro.put("GINA_LINK_TILE_MODE", "TILE");
         }
      }
   }

   public static boolean isNotifyAdminManagerUsed() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), 9L, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyNotifications", "ENABLED"), 1L, 0));
         List notifyAdminEmailsList = DBUtil.getColumnValues("PolicyNotifications", "MAIL_ID", criteria);
         return notifyAdmin(notifyAdminEmailsList);
      } catch (Exception var2) {
         out.log(Level.SEVERE, "isNotifyAdminManagerUsed : Exception - ", (Throwable)var2);
         return false;
      }
   }

   public static boolean isNotifyAdminManagerFailureUsed() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), 32L, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyNotifications", "ENABLED"), 1L, 0));
         List notifyAdminEmailsList = DBUtil.getColumnValues("PolicyNotifications", "MAIL_ID", criteria);
         return notifyAdmin(notifyAdminEmailsList);
      } catch (Exception var2) {
         out.log(Level.SEVERE, "isNotifyAdminManagerFailureUsed : Exception - ", (Throwable)var2);
         return false;
      }
   }

   public static boolean notifyAdmin(List notifyAdminEmailsList) {
      if (notifyAdminEmailsList != null) {
         for (Object emails : notifyAdminEmailsList) {
            if (emails != null && !((String)emails).isEmpty()) {
               Set<String> emailSet = new HashSet<>(new ArrayList<>(Arrays.asList(((String)emails).split(","))));
               if (emailSet.size() == 1 && !emailSet.contains("%manager%") || emailSet.size() > 1) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static Vector<Properties> getMFAConfigData() {
      Vector<Properties> mfaUsageData = new Vector<>();

      try {
         out.log(Level.INFO, "METrackHandler getMFAConfigData called");
         final Long technicianPolicyId = PolicyHandler.getTechnicianPolicyID();
         Long localUserPolicyId = PolicyHandler.getLocalUserPolicyID();
         final String rpModule = String.valueOf(MFAConstants.MFAAccessModule.RESET_MODULE_ID);
         final String uaModule = String.valueOf(MFAConstants.MFAAccessModule.UNLOCK_MODULE_ID);
         final String tfaModule = String.valueOf(MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID);
         final String ssoModule = String.valueOf(MFAConstants.MFAAccessModule.SSO_LOGIN_MODULE_ID);
         final String winTFAModule = String.valueOf(MFAConstants.MFAAccessModule.MACHINE_LOGIN_MODULE_ID);
         final String vpnModule = String.valueOf(MFAConstants.MFAAccessModule.VPN_LOGIN_MODULE_ID);
         final String owaModule = String.valueOf(MFAConstants.MFAAccessModule.OWA_LOGIN_MODULE_ID);
         final String offlineMFAModule = String.valueOf(MFAConstants.MFAAccessModule.OFFLINE_LOGIN_MODULE_ID);
         Map<String, DataObject> mfaModuleDOs = new HashMap<String, DataObject>() {
            {
               this.put("SSPEnrollmentSettings", DBUtil.getDataObject("SSPEnrollmentSettings", null));
               this.put(
                  rpModule,
                  DBUtil.getDataObject(
                     "SSPMFASettings",
                     new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), technicianPolicyId, 1, false)
                        .and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), rpModule, 0))
                  )
               );
               this.put(
                  uaModule,
                  DBUtil.getDataObject(
                     "SSPMFASettings",
                     new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), technicianPolicyId, 1, false)
                        .and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), uaModule, 0))
                  )
               );
               this.put(tfaModule, DBUtil.getDataObject("SSPMFASettings", new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), tfaModule, 0)));
               this.put(
                  ssoModule,
                  DBUtil.getDataObject(
                     "SSPMFASettings",
                     new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), technicianPolicyId, 1, false)
                        .and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), ssoModule, 0))
                  )
               );
               this.put(
                  winTFAModule,
                  DBUtil.getDataObject(
                     "SSPMFASettings",
                     new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), technicianPolicyId, 1, false)
                        .and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), winTFAModule, 0))
                  )
               );
               this.put(
                  vpnModule,
                  DBUtil.getDataObject(
                     "SSPMFASettings",
                     new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), technicianPolicyId, 1, false)
                        .and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), vpnModule, 0))
                  )
               );
               this.put(
                  owaModule,
                  DBUtil.getDataObject(
                     "SSPMFASettings",
                     new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), technicianPolicyId, 1, false)
                        .and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), owaModule, 0))
                  )
               );
               this.put(
                  offlineMFAModule,
                  DBUtil.getDataObject(
                     "SSPMFASettings",
                     new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), technicianPolicyId, 1, false)
                        .and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), offlineMFAModule, 0))
                  )
               );
            }
         };
         Map<String, String> mfaModulesFormColMappings = new HashMap<String, String>() {
            {
               this.put("SSPEnrollmentSettings", "ENROLLMENT");
               this.put(rpModule, "RP_MFA");
               this.put(uaModule, "UA_MFA");
               this.put(tfaModule, "SSP_MFA");
               this.put(ssoModule, "SSO_LOGIN_MFA");
               this.put(winTFAModule, "MACHINE_MFA");
               this.put(vpnModule, "VPN_MFA");
               this.put(owaModule, "OWA_MFA");
               this.put(offlineMFAModule, "OFFLINE_MACHINE_MFA");
            }
         };
         JSONObject authDetails = MFAConfigurationHandler.getAuthenticatorDetails();
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(Locale.US);
         Iterator<String> iterator = authDetails.keys();

         while (iterator.hasNext()) {
            String authIdStr = iterator.next();
            JSONObject authObject = authDetails.getJSONObject(authIdStr);
            Long authId = Long.parseLong(authIdStr);
            Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentSettings", "IS_ENABLED"), true, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentSettings", "AUTHENTICATOR_ID"), authId, 0));
            Row row = mfaModuleDOs.get("SSPEnrollmentSettings").getRow("SSPEnrollmentSettings", criteria);
            if (row != null) {
               Properties mfaAuthConfigData = new Properties();
               mfaAuthConfigData.put("AUTHENTICATOR", rb.getString(authObject.optString("AUTHENTICATOR_DISPLAY_NAME", null)));
               mfaAuthConfigData.put("CONFIGURED", true);

               for (Entry<String, DataObject> mfaModuleDOEntry : mfaModuleDOs.entrySet()) {
                  String tableName = "SSPEnrollmentSettings".equalsIgnoreCase(mfaModuleDOEntry.getKey()) ? "SSPEnrollmentSettings" : "SSPMFASettings";
                  if (tfaModule.equalsIgnoreCase(mfaModuleDOEntry.getKey())) {
                     Criteria enabledCrit = new Criteria(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"), authId, 0);
                     enabledCrit = enabledCrit.and(new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0));
                     enabledCrit = enabledCrit.and(new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), technicianPolicyId, 0));
                     enabledCrit = enabledCrit.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), mfaModuleDOEntry.getKey(), 0));
                     row = mfaModuleDOEntry.getValue().getRow("SSPMFASettings", enabledCrit);
                     mfaAuthConfigData.put("SSP_ADMIN_MFA", row != null ? "yes" : "no");
                  }

                  if (winTFAModule.equalsIgnoreCase(mfaModuleDOEntry.getKey())) {
                     if (localUserPolicyId != 0L) {
                        Criteria enabledCrit = new Criteria(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"), authId, 0);
                        enabledCrit = enabledCrit.and(new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0));
                        enabledCrit = enabledCrit.and(new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), localUserPolicyId, 0));
                        enabledCrit = enabledCrit.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), mfaModuleDOEntry.getKey(), 0));
                        Criteria mandatoryCrit = enabledCrit.and(new Criteria(Column.getColumn(tableName, "IS_MANDATORY"), true, 0));
                        row = mfaModuleDOEntry.getValue().getRow("SSPMFASettings", mandatoryCrit);
                        if (row == null) {
                           row = mfaModuleDOEntry.getValue().getRow(tableName, enabledCrit);
                           mfaAuthConfigData.put("MACHINE_MFA_LOCAL_USER", row != null ? "yes" : "no");
                        } else {
                           mfaAuthConfigData.put("MACHINE_MFA_LOCAL_USER", "mandatory");
                        }
                     } else {
                        mfaAuthConfigData.put("MACHINE_MFA_LOCAL_USER", "no");
                     }
                  }

                  Criteria enabledCrit = new Criteria(Column.getColumn(tableName, "AUTHENTICATOR_ID"), authId, 0);
                  enabledCrit = enabledCrit.and(new Criteria(Column.getColumn(tableName, "IS_ENABLED"), true, 0));
                  enabledCrit = enabledCrit.and(new Criteria(Column.getColumn(tableName, "POLICY_ID"), technicianPolicyId, 1));
                  if (localUserPolicyId != 0L) {
                     enabledCrit = enabledCrit.and(new Criteria(Column.getColumn(tableName, "POLICY_ID"), localUserPolicyId, 1));
                  }

                  if (!tableName.equalsIgnoreCase("SSPEnrollmentSettings")) {
                     enabledCrit = enabledCrit.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), mfaModuleDOEntry.getKey(), 0));
                  }

                  Criteria mandatoryCrit = enabledCrit.and(new Criteria(Column.getColumn(tableName, "IS_MANDATORY"), true, 0));
                  row = mfaModuleDOEntry.getValue().getRow(tableName, mandatoryCrit);
                  if (row == null) {
                     row = mfaModuleDOEntry.getValue().getRow(tableName, enabledCrit);
                     mfaAuthConfigData.put(mfaModulesFormColMappings.get(mfaModuleDOEntry.getKey()), row != null ? "yes" : "no");
                  } else {
                     mfaAuthConfigData.put(mfaModulesFormColMappings.get(mfaModuleDOEntry.getKey()), "mandatory");
                  }
               }

               if (authId.equals(MFAConfigurationHandler.DUO_VERIFICATION_ID)) {
                  setDUOAuthProps(mfaAuthConfigData);
               }

               if (authId.equals(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
                  JSONObject data = new JSONObject();
                  data.put("IS_CUSTOM_TOTP_SOFTWARE_CONFIGURED", "no");
                  data.put("IS_CUSTOM_TOTP_HARDWARE_CONFIGURED", "no");
                  List customTOTPTokenType = DBUtil.getColumnValues("SSPCustomTOTPConfiguration", "IS_HARDWARE_TOKEN");
                  if (customTOTPTokenType != null && customTOTPTokenType.contains(false)) {
                     data.put("IS_CUSTOM_TOTP_SOFTWARE_CONFIGURED", "yes");
                  }

                  if (customTOTPTokenType != null && customTOTPTokenType.contains(true)) {
                     data.put("IS_CUSTOM_TOTP_HARDWARE_CONFIGURED", "yes");
                  }

                  mfaAuthConfigData.put("AUTH_PROPS", data.toString());
               }

               mfaUsageData.add(mfaAuthConfigData);
            }
         }

         out.log(Level.INFO, "METrackHandler getMFAConfigData ends");
      } catch (Exception var27) {
         out.log(Level.SEVERE, "getMFAConfigData : Exception - ", (Throwable)var27);
      }

      return mfaUsageData;
   }

   private static void setDUOAuthProps(Properties prop) {
      try {
         JSONObject data = new JSONObject();
         Criteria authApiCrit = new Criteria(Column.getColumn("SSPDuoConfiguration", "I_KEY_AUTHAPI"), null, 1);
         authApiCrit = authApiCrit.and(new Criteria(Column.getColumn("SSPDuoConfiguration", "I_KEY_AUTHAPI"), "", 1));
         Criteria dmpApiCrit = new Criteria(Column.getColumn("SSPDuoConfiguration", "I_KEY_DMP"), null, 1);
         dmpApiCrit = dmpApiCrit.and(new Criteria(Column.getColumn("SSPDuoConfiguration", "I_KEY_DMP"), "", 1));
         data.put("DUO_AUTH_API_ENABLED", DBUtil.getRowsCount("SSPDuoConfiguration", authApiCrit) > 0);
         data.put("DUO_DEVICE_MGMT_ENABLED", DBUtil.getRowsCount("SSPDuoConfiguration", dmpApiCrit) > 0);
         prop.put("AUTH_PROPS", data.toString());
      } catch (Exception var4) {
         out.log(Level.INFO, var4.getMessage());
      }
   }

   public static Vector<Properties> getMFAUsageData() {
      Vector<Properties> mfaUsageData = new Vector<>();
      RelationalAPI relationalAPI = RelationalAPI.getInstance();
      Connection connection = null;
      ResultSet dataSet = null;
      Statement statement = null;
      String unionQuery = getMFAUsageAuditData("SSPMFAAudit", "SSPAuthenticatorAudit");

      try {
         out.log(Level.INFO, "METrackHandler getMFAUsageData called");
         Map<String, String[]> mfaActionMappings = new HashMap<String, String[]>() {
            {
               this.put("RP_UA_MFA", new String[]{"adssp.mfa.module.reset_password", "adssp.mfa.module.unlock_account"});
               this.put("SSP_LOGIN_MFA", new String[]{"adssp.mfa.module.adssp_login_mfa"});
               this.put("MACHINE_LOGIN_MFA", new String[]{"adssp.mfa.module.machine_login_mfa"});
               this.put("VPN_LOGIN_MFA", new String[]{"adssp.mfa.module.vpn_login_mfa"});
               this.put("SSO_LOGIN_MFA", new String[]{"adssp.mfa.module.sso_login_mfa"});
               this.put("UAC_LOGIN_MFA", new String[]{"adssp.mfa.module.machine.uac_mfa"});
               this.put("RDP_LOGIN_MFA", new String[]{"adssp.mfa.module.machine.rdp_mfa"});
               this.put("RDP_CLIENT_LOGIN_MFA", new String[]{"adssp.mfa.module.machine.rdp_client_mfa"});
               this.put("UNLOCK_MFA", new String[]{"adssp.mfa.module.machine.unlock_mfa"});
               this.put("OWA_LOGIN_MFA", new String[]{"adssp.mfa.module.owa_login_mfa"});
            }
         };
         Map<String, String> mfaAccessModeMappings = new HashMap<String, String>() {
            {
               this.put("adssp.mfa.access_mode.desktop", "SYSTEM_WEB");
               this.put("adssp.mfa.access_mode.mobile_site", "MOBILE_WEB");
               this.put("adssp.mfa.access_mode.ios_napp", "IOS_APP");
               this.put("adssp.mfa.access_mode.android_napp", "ANDROID_APP");
               this.put("adssp.mfa.access_mode.windows_agent", "WIN_AGENT");
               this.put("adssp.mfa.access_mode.mac_agent", "MAC_AGENT");
               this.put("adssp.mfa.access_mode.linux_agent", "LINUX_AGENT");
               this.put("adssp.mfa.access_mode.vpn_radiusapp", "VPN_SERVER");
            }
         };
         Map<String, String[]> mfaActionsAccessModeMappings = new HashMap<String, String[]>() {
            {
               this.put(
                  "RP_UA_MFA",
                  new String[]{
                     "adssp.mfa.access_mode.desktop",
                     "adssp.mfa.access_mode.mobile_site",
                     "adssp.mfa.access_mode.ios_napp",
                     "adssp.mfa.access_mode.android_napp",
                     "adssp.mfa.access_mode.windows_agent",
                     "adssp.mfa.access_mode.mac_agent",
                     "adssp.mfa.access_mode.linux_agent"
                  }
               );
               this.put(
                  "SSP_LOGIN_MFA",
                  new String[]{
                     "adssp.mfa.access_mode.desktop",
                     "adssp.mfa.access_mode.mobile_site",
                     "adssp.mfa.access_mode.ios_napp",
                     "adssp.mfa.access_mode.android_napp"
                  }
               );
               this.put("SSO_LOGIN_MFA", new String[]{"adssp.mfa.access_mode.desktop"});
               this.put(
                  "MACHINE_LOGIN_MFA",
                  new String[]{"adssp.mfa.access_mode.windows_agent", "adssp.mfa.access_mode.mac_agent", "adssp.mfa.access_mode.linux_agent"}
               );
               this.put("VPN_LOGIN_MFA", new String[]{"adssp.mfa.access_mode.vpn_radiusapp"});
               this.put("UAC_LOGIN_MFA", new String[]{"adssp.mfa.access_mode.windows_agent"});
               this.put("RDP_LOGIN_MFA", new String[]{"adssp.mfa.access_mode.windows_agent"});
               this.put("RDP_CLIENT_LOGIN_MFA", new String[]{"adssp.mfa.access_mode.windows_agent"});
               this.put("UNLOCK_MFA", new String[]{"adssp.mfa.access_mode.windows_agent"});
               this.put("OWA_LOGIN_MFA", new String[]{"adssp.mfa.access_mode.desktop"});
            }
         };
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(Locale.US);

         try {
            JSONObject authDetails = MFAConfigurationHandler.getAuthenticatorDetails();
            connection = relationalAPI.getConnection();
            statement = connection.createStatement();
            Iterator<String> iterator = authDetails.keys();

            while (iterator.hasNext()) {
               String authIdStr = iterator.next();
               Long authId = Long.parseLong(authIdStr);

               for (Entry<String, String[]> key : mfaActionMappings.entrySet()) {
                  Properties mfaAuthActionUsageData = new Properties();
                  mfaAuthActionUsageData.put("AUTHENTICATOR", rb.getString(authDetails.getJSONObject(authIdStr).getString("AUTHENTICATOR_DISPLAY_NAME")));
                  String actionName = key.getKey();
                  String moduleNames = "'" + String.join("', '", mfaActionMappings.get(actionName)) + "'";
                  String moduleCriteria = " AND MFA_USAGE_UNION_TABLE.MODULE_DISPLAY_NAME IN (" + moduleNames + ") ";
                  long totalCount = 0L;
                  String[] accessModesTypesArry = mfaActionsAccessModeMappings.get(actionName);

                  for (String accessModeName : accessModesTypesArry) {
                     StringBuffer resultQuery = getMFAUsageQuery(unionQuery, authId, moduleCriteria, accessModeName);
                     if ("adssp.mfa.access_mode.windows_agent".equalsIgnoreCase(accessModeName)) {
                        StringBuffer localUseResultQuery = getMFAUsageQuery(unionQuery, authId, moduleCriteria, accessModeName);
                        localUseResultQuery.append(
                           " AND MFA_USAGE_UNION_TABLE.DOMAIN_NAME = 'localusers.domain' AND MFA_USAGE_UNION_TABLE.POLICY_NAME = 'localusers.domain'"
                        );
                        dataSet = QueryUtil.executeQuery("", statement, localUseResultQuery.toString(), false);
                        Long accessModesUsageCount = 0L;
                        if (dataSet.next()) {
                           accessModesUsageCount = dataSet.getLong(1);
                        }

                        totalCount += accessModesUsageCount;
                        mfaAuthActionUsageData.put("WIN_AGENT_LOCAL_USER", accessModesUsageCount);
                        dataSet.close();
                        resultQuery.append(
                           " AND MFA_USAGE_UNION_TABLE.DOMAIN_NAME != 'localusers.domain' AND MFA_USAGE_UNION_TABLE.POLICY_NAME != 'localusers.domain'"
                        );
                     }

                     dataSet = QueryUtil.executeQuery("", statement, resultQuery.toString(), false);
                     Long accessModesUsageCount = 0L;
                     if (dataSet.next()) {
                        accessModesUsageCount = dataSet.getLong(1);
                     }

                     totalCount += accessModesUsageCount;
                     mfaAuthActionUsageData.put(mfaAccessModeMappings.get(accessModeName), accessModesUsageCount);
                     dataSet.close();
                  }

                  mfaAuthActionUsageData.put("TOTAL_USAGE", totalCount);
                  mfaAuthActionUsageData.put("MFA_FOR", actionName);
                  if (totalCount > 0L) {
                     mfaUsageData.add(mfaAuthActionUsageData);
                  }
               }
            }
         } catch (Exception var40) {
            out.log(Level.SEVERE, "Exception in getMFAUsageData ::", (Throwable)var40);
         } finally {
            DBUtil.closeQuietly(connection, dataSet, statement);
         }

         out.log(Level.INFO, "METrackHandler getMFAUsageData ends");
      } catch (Exception var42) {
         out.log(Level.SEVERE, "getMFAUsageData : Exception - ", (Throwable)var42);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return mfaUsageData;
   }

   public static StringBuffer getMFAUsageQuery(String unionQuery, Long authId, String moduleCriteria, String accessModeName) {
      StringBuffer resultQuery = new StringBuffer("Select COUNT(AUDIT_ID) FROM ");
      resultQuery.append("( " + unionQuery + " ) AS MFA_USAGE_UNION_TABLE");
      resultQuery.append(" WHERE MFA_USAGE_UNION_TABLE.AUTHENTICATOR_ID = '" + authId + "'");
      resultQuery.append(moduleCriteria);
      resultQuery.append(" AND MFA_USAGE_UNION_TABLE.ACCESS_MODE_DISPLAY_NAME = '" + accessModeName + "'");
      return resultQuery;
   }

   public static Vector<Properties> getMFASettingsData() {
      Vector<Properties> mfaSettingsUsageData = new Vector<>();

      try {
         out.log(Level.INFO, "METrackHandler getMFASettingsData called");
         Properties mfaSettingsProps = new Properties();
         Map<String, METrackHandler.SingleRowMEFormColDef> mfaSettingsDefinition = new HashMap<>();
         mfaSettingsDefinition.put(
            "IS_VC_MAIL_MANAGER_ENABLED",
            () -> {
               return DBUtil.isRowExist(
                  new String[]{"NOTIFY_VC_MANAGER", "NOTIFY_VC_AS_CC_EMAIL_ADDRESS"},
                  new Object[]{1L, "*%manager%*"},
                  new int[]{0, 2},
                  new boolean[]{true},
                  "SSPSecurity"
               );
            }
         );
         mfaSettingsDefinition.put(
            "IS_VC_MAIL_CC_ENABLED",
            () -> {
               List vcNotifEmailsList = DBUtil.getColumnValues(
                  "SSPSecurity", "NOTIFY_VC_AS_CC_EMAIL_ADDRESS", new Criteria(Column.getColumn("SSPSecurity", "NOTIFY_VC_MANAGER"), 1L, 0)
               );
               if (vcNotifEmailsList != null) {
                  for (Object emails : vcNotifEmailsList) {
                     if (emails != null && !((String)emails).isEmpty()) {
                        Set<String> emailSet = new HashSet<>(new ArrayList<>(Arrays.asList(((String)emails).split(","))));
                        if (emailSet.size() == 1 && !emailSet.contains("%manager%") || emailSet.size() > 1) {
                           return true;
                        }
                     }
                  }
               }

               return false;
            }
         );
         mfaSettingsDefinition.put("VC_LENGTH_LIST", () -> {
            List vcLengthList = DBUtil.getColumnValues("SSPSecurity", "VERIFICATION_CODE_LENGTH", null);
            return vcLengthList.toString();
         });
         mfaSettingsDefinition.put("SYS_MFA_FORCE_ENROLLMENT", () -> {
            return DBUtil.isRowExist(new String[]{"SYSTEM_MFA_UNENROLLED_ACTION"}, new Integer[]{3}, new int[]{0}, null, "SSPSecurity");
         });
         mfaSettingsDefinition.put("PWDLESS_PROD_LOGIN_MFA", () -> {
            return DBUtil.isRowExist(new String[]{"PRODUCT_MFA_PWDLESS_LOGIN"}, new Boolean[]{true}, new int[]{0}, null, "SSPSecurity");
         });
         mfaSettingsDefinition.put("PWDLESS_SSO_LOGIN_MFA", () -> {
            return DBUtil.isRowExist(new String[]{"SSO_APPS_MFA_PWDLESS_LOGIN"}, new Boolean[]{true}, new int[]{0}, null, "SSPSecurity");
         });
         mfaSettingsDefinition.put(
            "SEC_MAIL_MOB_ENROLLMENT",
            () -> {
               boolean isForced = false;
               StringBuilder forcedFor = new StringBuilder();
               List vcBitMaskList = DBUtil.getColumnValues(
                  "SSPPCPOLICYVSMODULES", "FLAG_BIT_VALS", new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), 1L, 0)
               );
               if (vcBitMaskList != null) {
                  for (Object vcBitMask : vcBitMaskList) {
                     boolean forceSecMail = MFAAdvancedConfigHandler.getBitValue(MFAAdvancedConfigHandler.getFlagPos(1L), (Long)vcBitMask).equals("1");
                     boolean forceSecMob = MFAAdvancedConfigHandler.getBitValue(MFAAdvancedConfigHandler.getFlagPos(2L), (Long)vcBitMask).equals("1");
                     if (!isForced && (forceSecMail || forceSecMob)) {
                        isForced = true;
                     }

                     if (forcedFor.indexOf("Mail") == -1 && forceSecMail) {
                        if (forcedFor.length() > 0) {
                           forcedFor.insert(0, ",");
                        }

                        forcedFor.insert(0, "Mail");
                     }

                     if (forcedFor.indexOf("Mobile") == -1 && forceSecMob) {
                        if (forcedFor.length() > 0) {
                           forcedFor.append(",");
                        }

                        forcedFor.append("Mobile");
                     }

                     if (isForced && forcedFor.equals("Mail,Mobile")) {
                        break;
                     }
                  }
               }

               JSONObject result = new JSONObject();
               result.put("IS_FORCED", isForced);
               result.put("FORCED_FOR", forcedFor.length() != 0 ? forcedFor.toString() : "-");
               return result.toString();
            }
         );
         mfaSettingsDefinition.put(
            "SEC_MAIL_FORMAT",
            () -> {
               StringBuilder mailFormatTypes = new StringBuilder();
               JSONArray vcPolModuleArray = DBUtil.getTableData(
                  "SSPPCPOLICYVSMODULES",
                  new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), 1L, 0),
                  Arrays.asList("POLICY_ID", "FLAG_BIT_VALS")
               );

               for (int i = 0; i < vcPolModuleArray.length(); i++) {
                  JSONObject vcPolModuleRow = vcPolModuleArray.getJSONObject(i);
                  Long policyId = vcPolModuleRow.optLong("POLICY_ID");
                  Long vcBitMask = vcPolModuleRow.optLong("FLAG_BIT_VALS");
                  boolean forceSecMail = MFAAdvancedConfigHandler.getBitValue(MFAAdvancedConfigHandler.getFlagPos(1L), vcBitMask).equals("1");
                  boolean enableSecMail = MFAAdvancedConfigHandler.getBitValue(MFAAdvancedConfigHandler.getFlagPos(8L), vcBitMask).equals("1");
                  if (forceSecMail || enableSecMail) {
                     Integer mailRestrictType = (Integer)DBUtil.getColumnValue(
                        "SSPSecurity", "EMAIL_DOMAIN_RESTRICT_TYPE", new Criteria(Column.getColumn("SSPSecurity", "POLICY_ID"), policyId, 0)
                     );
                     if (mailRestrictType == 1 && mailFormatTypes.indexOf("Allow") == -1) {
                        if (mailFormatTypes.length() > 0) {
                           mailFormatTypes.insert(0, ",");
                        }

                        mailFormatTypes.insert(0, "Allow");
                     } else if (mailRestrictType == 2 && mailFormatTypes.indexOf("Deny") == -1) {
                        if (mailFormatTypes.length() > 0) {
                           mailFormatTypes.append(",");
                        }

                        mailFormatTypes.append("Deny");
                     }

                     if (mailFormatTypes.equals("Allow,Deny")) {
                        break;
                     }
                  }
               }

               return mailFormatTypes.length() != 0 ? mailFormatTypes.toString() : "-";
            }
         );
         mfaSettingsDefinition.put(
            "SEC_MOB_FORMAT",
            () -> {
               StringBuilder mobileFormatTypes = new StringBuilder();
               JSONArray vcPolModuleArray = DBUtil.getTableData(
                  "SSPPCPOLICYVSMODULES",
                  new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), 1L, 0),
                  Arrays.asList("POLICY_ID", "FLAG_BIT_VALS")
               );

               for (int i = 0; i < vcPolModuleArray.length(); i++) {
                  JSONObject vcPolModuleRow = vcPolModuleArray.getJSONObject(i);
                  Long policyId = vcPolModuleRow.optLong("POLICY_ID");
                  Long vcBitMask = vcPolModuleRow.optLong("FLAG_BIT_VALS");
                  boolean forceSecMob = MFAAdvancedConfigHandler.getBitValue(MFAAdvancedConfigHandler.getFlagPos(2L), vcBitMask).equals("1");
                  boolean enableSecMob = MFAAdvancedConfigHandler.getBitValue(MFAAdvancedConfigHandler.getFlagPos(16L), vcBitMask).equals("1");
                  if (forceSecMob || enableSecMob) {
                     Integer mobRestrictType = (Integer)DBUtil.getColumnValue(
                        "SSPSecurity", "MOBILE_FORMAT_RESTRICT_TYPE", new Criteria(Column.getColumn("SSPSecurity", "POLICY_ID"), policyId, 0)
                     );
                     if (mobRestrictType == 1 && mobileFormatTypes.indexOf("Allow") == -1) {
                        if (mobileFormatTypes.length() > 0) {
                           mobileFormatTypes.insert(0, ",");
                        }

                        mobileFormatTypes.insert(0, "Allow");
                     } else if (mobRestrictType == 2 && mobileFormatTypes.indexOf("Deny") == -1) {
                        if (mobileFormatTypes.length() > 0) {
                           mobileFormatTypes.append(",");
                        }

                        mobileFormatTypes.append("Deny");
                     }

                     if (mobileFormatTypes.equals("Allow,Deny")) {
                        break;
                     }
                  }
               }

               return mobileFormatTypes.length() != 0 ? mobileFormatTypes.toString() : "-";
            }
         );
         mfaSettingsDefinition.put("IS_BACKUP_CODE_ENABLED", () -> {
            return DBUtil.isRowExist(new String[]{"BACKUP_VERIFICATION_CODE_ENABLED"}, new Long[]{1L}, new int[]{0}, null, "SSPSecurity");
         });
         mfaSettingsDefinition.put("MFA_TRUST_ENABLED", () -> {
            JSONObject result = new JSONObject();
            result.put("TRUST_PRODUCT_MFA", DBUtil.isRowExist(new String[]{"TFA_COOKIE_VALIDITY"}, new Long[]{0L}, new int[]{5}, null, "SSPSecurity"));
            result.put("TRUST_SSO_APPS_MFA", DBUtil.isRowExist(new String[]{"SSO_APPS_MFA_TRUST_VALIDITY"}, new Long[]{0L}, new int[]{5}, null, "SSPSecurity"));
            result.put("TRUST_MACHINE_MFA", DBUtil.isRowExist(new String[]{"ENDPOINT_MFA_TRUST_VALIDITY"}, new Long[]{0L}, new int[]{5}, null, "SSPSecurity"));
            result.put("TRUST_OWA_MFA", DBUtil.isRowExist(new String[]{"OWA_MFA_TRUST_VALIDITY"}, new Long[]{0L}, new int[]{5}, null, "SSPSecurity"));
            return result.toString();
         });
         mfaSettingsDefinition.put("RP_ALLOW_PARTIAL_ENROLL_USER", () -> {
            return DBUtil.isRowExist(new String[]{"ENROLL_DURING_RP"}, new Long[]{1L}, new int[]{0}, null, "SSPSecurity");
         });
         mfaSettingsDefinition.put("UA_ALLOW_PARTIAL_ENROLL_USER", () -> {
            return DBUtil.isRowExist(new String[]{"ENROLL_DURING_UA"}, new Long[]{1L}, new int[]{0}, null, "SSPSecurity");
         });
         mfaSettingsDefinition.put(
            "MACHINE_MFA_ENABLED_MODULES",
            () -> {
               JSONObject result = new JSONObject();
               JSONObject usageScenarios = MFAUtil.getMachineMFAScenarioDetails(
                  (Integer)AgentSchedulerHandler.getCustomPropValue("MACHINE_MFA_USAGE_SCENARIO_MASK")
               );
               result.put("LOGON_MFA", usageScenarios.getBoolean(MFAConstants.MachineMFAUsageScenario.LOGON.name()));
               result.put("UNLOCK_MFA", usageScenarios.getBoolean(MFAConstants.MachineMFAUsageScenario.UNLOCK.name()));
               result.put("RDP_MFA", usageScenarios.getBoolean(MFAConstants.MachineMFAUsageScenario.RDP.name()));
               result.put("UAC_MFA", usageScenarios.getBoolean(MFAConstants.MachineMFAUsageScenario.UAC.name()));
               result.put("RDP_CLIENT_MFA", usageScenarios.getBoolean(MFAConstants.MachineMFAUsageScenario.RDP_CLIENT.name()));
               return result.toString();
            }
         );
         Long enforcedADComputersCount = MachineMFAHandler.getEnforcedComputersCount(false);
         mfaSettingsDefinition.put("MFA_ENFORCED_MACHINES_COUNT", () -> {
            return Long.toString(enforcedADComputersCount > 0L ? enforcedADComputersCount : -1L);
         });
         Long enforcedWorkgroupComputersCount = MachineMFAHandler.getEnforcedComputersCount(true);
         mfaSettingsDefinition.put("MFA_ENFORCED_WORKGROUP_MACHINES_COUNT", () -> {
            return Long.toString(enforcedWorkgroupComputersCount > 0L ? enforcedWorkgroupComputersCount : -1L);
         });
         mfaSettingsDefinition.put(
            "OFFLINE_MACHINE_MFA_SETTINGS",
            () -> {
               JSONObject result = new JSONObject();

               try {
                  List policyList = DBUtil.getColumnValues(
                     "SSPMFASettings",
                     "POLICY_ID",
                     new Criteria(new Column("SSPMFASettings", "IS_ENABLED"), true, 0)
                        .and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAConstants.MFAAccessModule.OFFLINE_LOGIN_MODULE_ID, 0))
                  );
                  if (policyList == null || policyList.isEmpty()) {
                     return result.toString();
                  }

                  HashSet<Integer> policySet = new HashSet<>(policyList);
                  Criteria crit = new Criteria(Column.getColumn("SSPOfflineMFASettings", "POLICY_ID"), policySet.toArray(), 8);
                  DataObject dataObject = DBUtil.getDataObject("SSPOfflineMFASettings", crit);
                  if (!dataObject.isEmpty()) {
                     Iterator it = dataObject.getRows("SSPOfflineMFASettings", new Criteria(new Column("SSPOfflineMFASettings", "LIMIT_TYPE"), 1L, 0));
                     Boolean isDaysLimitUsed = it.hasNext();
                     List<Long> daysValues = new ArrayList<>();

                     while (it.hasNext()) {
                        Row r = (Row)it.next();
                        daysValues.add((Long)r.get("LIMIT_VALUE"));
                     }

                     it = dataObject.getRows("SSPOfflineMFASettings", new Criteria(new Column("SSPOfflineMFASettings", "LIMIT_TYPE"), 2L, 0));
                     Boolean isAttemptsLimitUsed = it.hasNext();
                     List<Long> attemptsValues = new ArrayList<>();

                     while (it.hasNext()) {
                        Row r = (Row)it.next();
                        attemptsValues.add((Long)r.get("LIMIT_VALUE"));
                     }

                     it = dataObject.getRows("SSPOfflineMFASettings", new Criteria(new Column("SSPOfflineMFASettings", "IS_ENROLLMENT_FORCED"), true, 0));
                     Boolean isForceEnrollment = it.hasNext();
                     result.put("IS_DAYS_LIMIT_USED", isDaysLimitUsed);
                     result.put("IS_ATTEMPTS_LIMIT_USED", isAttemptsLimitUsed);
                     result.put("LIMIT_VALUE_DAYS", daysValues);
                     result.put("LIMIT_VALUE_ATTEMPTS", attemptsValues);
                     result.put("IS_OFFLINE_MFA_ENROLLMENT_FORCED", isForceEnrollment);
                  }
               } catch (Exception var11) {
                  out.log(Level.SEVERE, "Exception while fetching offline machine mfa settings", (Throwable)var11);
               }

               return result.toString();
            }
         );
         mfaSettingsDefinition.put("POLICY_BASED_MACHINE_MFA_USAGE_SCENARIO", () -> {
            List usageScenarioList = DBUtil.getColumnValues("SSPSecurity", "MACHINE_MFA_USAGE_SCENARIO_MASK", null);
            JSONObject result = new JSONObject();
            boolean logonFound = false;
            boolean unlockFound = false;
            boolean rdpFound = false;
            boolean uacFound = false;
            boolean rdpClientFound = false;

            for (Object bitValueObj : usageScenarioList) {
               Integer bitValue = (Integer)bitValueObj;
               if (!logonFound && (bitValue & MFAConstants.MachineMFAUsageScenario.LOGON.getBitValue()) != 0) {
                  logonFound = true;
               }

               if (!unlockFound && (bitValue & MFAConstants.MachineMFAUsageScenario.UNLOCK.getBitValue()) != 0) {
                  unlockFound = true;
               }

               if (!rdpFound && (bitValue & MFAConstants.MachineMFAUsageScenario.RDP.getBitValue()) != 0) {
                  rdpFound = true;
               }

               if (!uacFound && (bitValue & MFAConstants.MachineMFAUsageScenario.UAC.getBitValue()) != 0) {
                  uacFound = true;
               }

               if (!rdpClientFound && (bitValue & MFAConstants.MachineMFAUsageScenario.RDP_CLIENT.getBitValue()) != 0) {
                  rdpClientFound = true;
               }

               if (logonFound && unlockFound && rdpFound && uacFound && rdpClientFound) {
                  break;
               }
            }

            result.put("LOGON_MFA", logonFound);
            result.put("UNLOCK_MFA", unlockFound);
            result.put("RDP_MFA", rdpFound);
            result.put("UAC_MFA", uacFound);
            result.put("RDP_CLIENT_MFA", rdpClientFound);
            return result.toString();
         });
         mfaSettingsDefinition.put("VPN_MFA_SECURE_MAIL_VERIFICATION_MODE", () -> {
            return DBUtil.isRowExist(new String[]{"VPN_MFA_VERIFICATION_MODE"}, new Long[]{2L}, new int[]{0}, null, "SSPSecurity");
         });
         mfaSettingsDefinition.put("SEC_MAIL_MAX_LIMIT", () -> {
            List secMailMaxLimitList = DBUtil.getColumnValues("SSPSecurity", "SEC_MAIL_MAX_LIMIT", null);
            return secMailMaxLimitList.toString();
         });
         mfaSettingsDefinition.put("SEC_MOBILE_MAX_LIMIT", () -> {
            List secMobileMaxLimitList = DBUtil.getColumnValues("SSPSecurity", "SEC_MOBILE_MAX_LIMIT", null);
            return secMobileMaxLimitList.toString();
         });
         mfaSettingsDefinition.put("ALLOW_NOTENROLLED_USERS_FOR_OWA_MFA", () -> {
            return DBUtil.isRowExist(new String[]{"OWA_MFA_BYPASS_NOTENROLLED"}, new Boolean[]{true}, new int[]{0}, null, "SSPSecurity");
         });
         mfaSettingsDefinition.put("ALLOW_NOTENROLLED_USERS_FOR_VPN_MFA", () -> {
            return DBUtil.isRowExist(new String[]{"VPN_MFA_BYPASS_NOTENROLLED"}, new Boolean[]{true}, new int[]{0}, null, "SSPSecurity");
         });

         for (Entry<String, METrackHandler.SingleRowMEFormColDef> colDefEntry : mfaSettingsDefinition.entrySet()) {
            Object columnValue = colDefEntry.getValue().getValue();
            if (columnValue instanceof Boolean) {
               mfaSettingsProps.put(colDefEntry.getKey(), (Boolean)columnValue);
            } else if (columnValue instanceof String) {
               mfaSettingsProps.put(colDefEntry.getKey(), (String)columnValue);
            }
         }

         mfaSettingsUsageData.add(mfaSettingsProps);
         out.log(Level.INFO, "METrackHandler getMFASettingsData ends");
      } catch (Exception var8) {
         out.log(Level.SEVERE, "getMFASettingsData : Exception - ", (Throwable)var8);
      }

      return mfaSettingsUsageData;
   }

   public static String geEnabledNotificationModes(List<Long> notificationIds) {
      StringBuilder enabledMode = new StringBuilder();

      try {
         Iterator<Long> iter = notificationIds.iterator();

         while (iter.hasNext()) {
            Criteria criteria = new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), iter.next(), 0);
            criteria = criteria.and(new Criteria(Column.getColumn("PolicyNotifications", "ENABLED"), 1L, 0));
            DataObject dataObject = DBUtil.getDataObject("PolicyNotifications", criteria);
            if (!dataObject.isEmpty()) {
               if (!StringUtil.isEmpty(enabledMode.toString())) {
                  enabledMode.append(",");
               }

               Row row = dataObject.getFirstRow("PolicyNotifications");
               enabledMode.append((String)row.get("SEND_VIA"));
            }
         }

         if (StringUtil.isEmpty(enabledMode.toString())) {
            enabledMode.append("-");
         }
      } catch (Exception var6) {
         out.log(Level.SEVERE, "Exception in geEnabledNotificationModes method :: " + var6.getMessage(), (Throwable)var6);
      }

      return enabledMode.toString();
   }

   public static String getMFAUsageAuditData(String baseTableName, String mappingTableName) {
      StringBuffer unionQuery = new StringBuffer();
      RelationalAPI relationalAPI = RelationalAPI.getInstance();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), baseTableName, 0);
         DataObject dataObject = DBUtil.getPersistence().get("SSPMETATABLE", crit);
         if (!dataObject.isEmpty()) {
            DataObject authTableDataObject = null;
            if (!StringUtil.isEmpty(mappingTableName)) {
               authTableDataObject = DBUtil.getPersistence()
                  .get("SSPMETATABLE", new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), mappingTableName, 12));
            }

            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               Row authTableDataObjectRow = authTableDataObject.getRow(
                  "SSPMETATABLE",
                  new Criteria(
                     Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"), mappingTableName + lookUpTableName.substring(lookUpTableName.lastIndexOf("_")), 0
                  )
               );
               String authAuditTableName = (String)authTableDataObjectRow.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName) && ReportUtil.isAuditTableExist(authAuditTableName)) {
                  SelectQuery currentSelectQuery = (SelectQuery)getMFAUsageSelectQuery(lookUpTableName, authAuditTableName);
                  if (unionQuery.length() > 0) {
                     unionQuery.append(" UNION ALL ");
                  }

                  unionQuery.append(relationalAPI.getSelectSQL(currentSelectQuery));
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTableName)) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            SelectQuery currentSelectQuery = (SelectQuery)getMFAUsageSelectQuery(baseTableName, mappingTableName);
            unionQuery.append(relationalAPI.getSelectSQL(currentSelectQuery));
         }
      } catch (Exception var13) {
         out.log(Level.SEVERE, "Exception in getMFAUsageAuditData", (Throwable)var13);
      }

      return unionQuery.toString();
   }

   public static Query getMFAUsageSelectQuery(String baseTableName, String mappingTableName) {
      SelectQuery selectQuery = null;

      try {
         selectQuery = new SelectQueryImpl(Table.getTable(baseTableName));
         Join mfaAuditJoin = new Join(baseTableName, mappingTableName, new String[]{"AUDIT_ID"}, new String[]{"AUDIT_ID"}, 1);
         Join endPointModuleJoin = new Join(baseTableName, "SSPMFAEndpointModule", new String[]{"ENDPOINT_MODULE_ID"}, new String[]{"MODULE_ID"}, 1);
         Join mfaAccessModeJoin = new Join(baseTableName, "SSPMFAAccessMode", new String[]{"ACCESS_MODE_ID"}, new String[]{"ACCESS_MODE_ID"}, 1);
         selectQuery.addJoin(mfaAuditJoin);
         selectQuery.addJoin(endPointModuleJoin);
         selectQuery.addJoin(mfaAccessModeJoin);
         selectQuery.addSelectColumn(Column.getColumn(baseTableName, "AUDIT_ID"));
         selectQuery.addSelectColumn(Column.getColumn(mappingTableName, "AUTHENTICATOR_ID"));
         selectQuery.addSelectColumn(Column.getColumn(baseTableName, "ENDPOINT_MODULE_ID"));
         selectQuery.addSelectColumn(Column.getColumn(baseTableName, "ACCESS_MODE_ID"));
         selectQuery.addSelectColumn(Column.getColumn(baseTableName, "DOMAIN_NAME"));
         selectQuery.addSelectColumn(Column.getColumn(baseTableName, "POLICY_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFAEndpointModule", "MODULE_DISPLAY_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFAAccessMode", "ACCESS_MODE_DISPLAY_NAME"));
      } catch (Exception var6) {
         out.log(Level.SEVERE, "Exception in getMFAUsageSelectQuery ", (Throwable)var6);
      }

      return selectQuery;
   }

   public static String getQuery(
      String baseTableName,
      String mappingTableName,
      String mappingColumnName,
      String[] addJoinsTables,
      String[] joinTablesColumns,
      String[] selectColumns,
      String whereClause,
      JSONObject tablesVsCriteria
   ) {
      StringBuilder unionQuery = new StringBuilder();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), baseTableName, 0);
         DataObject dataObject = DBUtil.getPersistence().get("SSPMETATABLE", crit);
         DataObject authTableDataObject = null;
         String[] tableNames = JSONObject.getNames(tablesVsCriteria);
         String tableName = null;
         String columnName = null;
         String childTableName = null;
         String[] columnValues = new String[0];
         if (!dataObject.isEmpty()) {
            if (!StringUtil.isEmpty(mappingTableName)) {
               authTableDataObject = DBUtil.getPersistence()
                  .get("SSPMETATABLE", new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), mappingTableName, 12));
            }

            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (unionQuery.length() > 0) {
                  unionQuery.append(" UNION ALL ");
               }

               unionQuery.append("SELECT ");

               for (int i = 0; i < selectColumns.length; i++) {
                  unionQuery.append(lookUpTableName + "." + selectColumns[i] + " , ");
               }

               unionQuery.append(lookUpTableName + "." + mappingColumnName + " FROM  " + lookUpTableName);
               if (!authTableDataObject.isEmpty()) {
                  Row authTableDataObjectRow = authTableDataObject.getRow(
                     "SSPMETATABLE",
                     new Criteria(
                        Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"), mappingTableName + lookUpTableName.substring(lookUpTableName.lastIndexOf("_")), 0
                     )
                  );
                  childTableName = (String)authTableDataObjectRow.get("LOOKUP_TABLENAME");
                  unionQuery.append(
                     " INNER JOIN " + childTableName + " ON " + lookUpTableName + "." + mappingColumnName + " = " + childTableName + "." + mappingColumnName
                  );
               }

               for (int i = 0; i < addJoinsTables.length && i < joinTablesColumns.length; i++) {
                  unionQuery.append(
                     " INNER JOIN "
                        + addJoinsTables[i]
                        + " ON "
                        + lookUpTableName
                        + "."
                        + joinTablesColumns[i]
                        + " = "
                        + addJoinsTables[i]
                        + "."
                        + joinTablesColumns[i]
                  );
               }

               unionQuery.append(" WHERE ( ");

               for (int i = 0; i < tableNames.length; i++) {
                  tableName = tableNames[i];
                  columnName = JSONObject.getNames(tablesVsCriteria.optJSONObject(tableNames[i]))[0];
                  columnValues = (String[])tablesVsCriteria.optJSONObject(tableName).opt(columnName);
                  unionQuery.append(tableName + "." + columnName + " IN ('" + String.join("', '", columnValues) + "')");
                  if (i != tableNames.length - 1) {
                     unionQuery.append(" AND ");
                  }
               }

               unionQuery.append(" ) ");
               if (!whereClause.isEmpty()) {
                  unionQuery.append("AND (" + whereClause.replaceAll(mappingTableName, childTableName) + ")");
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTableName)) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            unionQuery.append("SELECT ");

            for (int ix = 0; ix < selectColumns.length; ix++) {
               unionQuery.append(baseTableName + "." + selectColumns[ix] + " , ");
            }

            unionQuery.append(baseTableName + "." + mappingColumnName + " FROM  " + baseTableName);
            if (!mappingTableName.isEmpty()) {
               unionQuery.append(
                  " INNER JOIN " + mappingTableName + " ON " + baseTableName + "." + mappingColumnName + " = " + baseTableName + "." + mappingColumnName
               );
            }

            for (int ix = 0; ix < addJoinsTables.length && ix < joinTablesColumns.length; ix++) {
               unionQuery.append(
                  " INNER JOIN "
                     + addJoinsTables[ix]
                     + " ON "
                     + baseTableName
                     + "."
                     + joinTablesColumns[ix]
                     + " = "
                     + addJoinsTables[ix]
                     + "."
                     + joinTablesColumns[ix]
               );
            }

            unionQuery.append(" WHERE ( ");

            for (int ix = 0; ix < tableNames.length; ix++) {
               tableName = tableNames[ix];
               columnName = JSONObject.getNames(tablesVsCriteria.optJSONObject(tableNames[ix]))[0];
               columnValues = (String[])tablesVsCriteria.optJSONObject(tableName).opt(columnName);
               unionQuery.append(tableName + "." + columnName + " IN ('" + String.join("', '", columnValues) + "')");
               if (ix != tableNames.length - 1) {
                  unionQuery.append(" AND ");
               }
            }

            unionQuery.append(" ) ");
            if (!whereClause.isEmpty()) {
               unionQuery.append("AND (" + whereClause + ")");
            }
         }
      } catch (Exception var21) {
         out.log(Level.INFO, var21.getMessage());
      }

      return unionQuery.toString();
   }

   @FunctionalInterface
   interface SingleRowMEFormColDef {
      Object getValue();
   }
}
