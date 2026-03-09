package com.adventnet.sym.adsm.common.server.metracker;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DBUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.util.BonitasUpload;
import com.me.tools.zcutil.METrack;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class METrackHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static METrackHandler handler = null;
   private DataObject dataObj = null;
   private int noOfClicks = 0;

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

   public static void disableScheduler(long scheduleId) {
      try {
         Criteria c = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Scheduled_Task", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("Scheduled_Task");
            r.set("ADMIN_STATUS", new Integer(4));
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
            out.log(Level.INFO, "Scheduler Disabled for " + scheduleId);
            METrack.disable();
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void enableScheduler(long scheduleId) {
      try {
         Criteria c = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Scheduled_Task", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("Scheduled_Task");
            r.set("ADMIN_STATUS", new Integer(3));
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
            out.log(Level.INFO, "Scheduler Disabled for " + scheduleId);
            METrack.enable();
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   private void getURLs() {
      try {
         this.dataObj = CommonUtil.getPersistence().get("METrackURL", (Criteria)null);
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
               this.noOfClicks++;
            }
         }

         if (this.noOfClicks == 10) {
            CommonUtil.getPersistence().update(this.dataObj);
            this.noOfClicks = 0;
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public void update() {
      try {
         CommonUtil.getPersistence().update(this.dataObj);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static Properties getProxySettings() {
      Properties MEProxyProp = new Properties();

      try {
         Properties proxyProp = ServerUtil.getProxySettings();
         if (proxyProp != null && !proxyProp.isEmpty()) {
            MEProxyProp.setProperty("host", (String)proxyProp.get("SERVER_NAME"));
            MEProxyProp.setProperty("username", (String)proxyProp.get("USER_NAME"));
            MEProxyProp.setProperty("port", (String)proxyProp.get("PORT"));
            MEProxyProp.setProperty("password", (String)proxyProp.get("PASSWORD"));
         }
      } catch (Exception var2) {
         out.log(Level.INFO, var2.getMessage());
      }

      return MEProxyProp;
   }

   public static int getDomainUsersCount(String domainName) {
      try {
         String tableName = CommonUtil.getDomainUserTableName(domainName);
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         return dataObject.size(tableName);
      } catch (Exception var3) {
         out.log(Level.INFO, var3.getMessage());
         return 0;
      }
   }

   public static int getDomainComputersCount(String domainName) {
      try {
         String tableName = CommonUtil.getDomainComputerTableName(domainName);
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         return dataObject.size(tableName);
      } catch (Exception var3) {
         out.log(Level.INFO, var3.getMessage());
         return 0;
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
         DataObject obj = CommonUtil.getPersistence().get("SSPMETATABLE", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPMETATABLE");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               lookUpTableName = (String)r.get("LOOKUP_TABLENAME");
               StringBuffer cntQuery = new StringBuffer("SELECT count(*) FROM ")
                  .append(lookUpTableName)
                  .append(" WHERE ")
                  .append(key[0])
                  .append("= '")
                  .append(value[0])
                  .append("' ");

               for (int i = 1; i < key.length; i++) {
                  cntQuery.append(" AND ");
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

         lookUpTableName = new String(tableName);
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(lookUpTableName));
         Column col = Column.getColumn(null, "*").count();
         sq.addSelectColumn(col);
         Criteria criteria = new Criteria(Column.getColumn(lookUpTableName, key[0]), value[0], 0);

         for (int i = 1; i < key.length; i++) {
            criteria = criteria.and(new Criteria(Column.getColumn(lookUpTableName, key[i]), value[i], 0));
         }

         sq.setCriteria(criteria);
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

   public static Long getUrlCount(String value) {
      Long count = 0L;

      try {
         Criteria criteria = new Criteria(Column.getColumn("METrackURL", "URL"), value, 0);
         DataObject obj = CommonUtil.getPersistence().get("METrackURL", criteria);
         count = (Long)obj.getFirstValue("METrackURL", "NO_OF_CLICKS");
      } catch (Exception var4) {
         out.log(Level.INFO, var4.getMessage());
      }

      return count;
   }

   public static Vector<Properties> getConfiguredIAMApps() {
      Vector<Properties> record = new Vector<>();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSIAMApplications");
         tableList.add("ADSIAMAppConfig");
         Long uniqueId = System.currentTimeMillis();
         DataObject dO = CommonUtil.getPersistence().get(tableList, (Criteria)null);
         Iterator<Row> it = dO.getRows("ADSIAMApplications");

         while (it.hasNext()) {
            Row appRow = it.next();
            int cAppCount = 0;
            String modules = "";
            Long appId = (Long)appRow.get("APP_ID");
            Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_ID"), appId, 0);
            c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfig", "IS_ENABLED"), "true", 0));

            for (Iterator<Row> cApps = dO.getRows("ADSIAMAppConfig", c); cApps.hasNext(); cAppCount++) {
               Row configRow = cApps.next();
               Long appConfigId = (Long)configRow.get("APP_CONFIG_ID");
               Criteria crit = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
               crit = crit.and(new Criteria(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "MODULES", 0));
               DataObject dataObject = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", crit);
               if (!dataObject.isEmpty()) {
                  Row confParamRow = dataObject.getFirstRow("ADSIAMAppConfigParams");
                  modules = modules + (String)confParamRow.get("PARAM_VALUE");
               }
            }

            Properties pro = new Properties();
            String appName = getIAMAppName(appId);
            pro.put("UNIQUE_ID", uniqueId);
            pro.put("Entity", appName);
            pro.put("Countvalue", cAppCount);
            pro.put("MODULES", modules);
            record.add(pro);
         }

         out.log(Level.INFO, "IAM App Data " + record);
      } catch (Exception var16) {
         out.log(Level.INFO, var16.getMessage());
      }

      return record;
   }

   public static String getIAMAppName(Long appId) {
      String appName = "";

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSIAMApplications");
         tableList.add("ADSIAMApplicationsProps");
         Criteria crit = new Criteria(Column.getColumn("ADSIAMApplications", "APP_ID"), appId, 0);
         DataObject dO = CommonUtil.getPersistence().get(tableList, crit);
         Iterator<Row> it1 = dO.getRows("ADSIAMApplications");
         Iterator<Row> it2 = dO.getRows("ADSIAMApplicationsProps");

         while (it1.hasNext()) {
            Row appRow = it1.next();
            Row appPropsRow = it2.next();
            Boolean isCustomSAMLApp = (Boolean)appPropsRow.get("IS_CUSTOM_SAML_APP");
            if (isCustomSAMLApp) {
               appName = (String)appRow.get("DISPLAY_NAME");
               appName = appName + "- Custom SAML App";
            } else {
               appName = (String)appRow.get("APP_NAME");
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, var10.getMessage());
      }

      return appName;
   }

   public static Vector<Properties> getConfiguredLocales() {
      Vector<Properties> record = new Vector<>();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("LocaleDetails");
         tableList.add("User_Locale");
         Long uniqueId = System.currentTimeMillis();
         DataObject dO = CommonUtil.getPersistence().get(tableList, (Criteria)null);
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

   public static void setMultiFactorAuthenticators(Properties pro) {
      try {
         Long moduleId = APCModuleHandler.getModuleId("ID_VERIFICATIONS");
         JSONArray flagNames = APCModuleHandler.getModuleFlagNames(moduleId);
         JSONArray bitValues = getModuleBitValue(moduleId);

         for (int i = 0; i < bitValues.length(); i++) {
            Long bitValue = bitValues.getLong(i);

            for (int j = 0; j < flagNames.length(); j++) {
               JSONObject flag = flagNames.getJSONObject(j);
               String flagName = flag.optString("FLAG_NAME", null);
               Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
               Long flagPos = APCModuleHandler.getFlagPos(flagBitVal);
               String isEnabled = APCModuleHandler.getBitValue(flagPos, bitValue);
               if (!pro.containsKey(flagName) || !pro.get(flagName).equals("1")) {
                  pro.put(flagName, isEnabled);
               }
            }
         }
      } catch (Exception var12) {
         out.log(Level.INFO, var12.getMessage());
      }
   }

   private static JSONArray getModuleBitValue(long moduleId) {
      JSONArray bitValues = null;

      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), moduleId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", c);
         if (!dataobject.isEmpty()) {
            bitValues = new JSONArray();
            Iterator it = dataobject.getRows("SSPPCPOLICYVSMODULES");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               bitValues.put((Long)r.get("FLAG_BIT_VALS"));
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, var7.getMessage());
      }

      return bitValues;
   }

   public static Vector rumAudit() {
      Logger logger = Logger.getLogger("ADSLogger");
      logger.log(Level.INFO, "rumAudit called");
      Vector<Properties> adsVec = new Vector<>();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         String productName = com.manageengine.ads.fw.util.CommonUtil.getProductName();
         Long lastFailedPPM = null;
         if (RoboUpdateUtil.isPreviousUpgradeFailed(productName)) {
            JSONObject failedDetails = RoboUpdateUtil.getFailedUpdateDetails(productName);
            if (failedDetails.has("BUILD_NO")) {
               lastFailedPPM = failedDetails.getLong("BUILD_NO");
            }
         }

         Persistence per = CommonUtil.getPersistence();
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
                  String messageContent = "PPM Migration has been failed for the Customer";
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

   public static boolean enrollDeviceDetails(int providerId, String deviceModel, String deviceId, String osVersion) throws Exception {
      try {
         DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPMobileDeviceAnalytics");
         r.set("PROVIDER_ID", providerId);
         r.set("DEVICE_MODEL", deviceModel);
         r.set("DEVICE_ID", deviceId);
         r.set("OS_VERSION", osVersion);
         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
         return true;
      } catch (Exception var6) {
         var6.printStackTrace();
         throw var6;
      }
   }

   public static int getCount(String tableName, Criteria crit) {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dataObj.isEmpty()) {
            return dataObj.size(tableName);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return 0;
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

   public static String getSecAttributes() {
      String secondaryAttributes = "";

      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPSecondaryAttributes", (Criteria)null);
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

   public static void setGINAinstallcount(Properties pro) {
      pro.put("GINA_WINDOWS", getGINAinstallcount("*windows*"));
      pro.put("GINA_MAC", getGINAinstallcount("mac os x"));
   }

   public static long getGINAinstallcount(String os) {
      long installCount = 0L;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         ArrayList<Properties> domainNamesList = DomainHandler.getDomainList(false);
         String baseTable = "AgentComputerDetails";
         String joinTable = "";
         Criteria c = new Criteria(Column.getColumn(baseTable, "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0, false);

         for (Properties p : domainNamesList) {
            String domainName = p.getProperty("DOMAIN_NAME");
            joinTable = CommonUtil.getDomainComputerTableName(domainName);
            SelectQuery curQuery = new SelectQueryImpl(new Table(baseTable));
            Criteria crit = c.and(new Criteria(Column.getColumn(joinTable, "OS"), os, 2, false));
            curQuery.setCriteria(crit);
            curQuery.addJoin(new Join(baseTable, joinTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
            curQuery.addSelectColumns(new ArrayList<>(Arrays.asList(Column.getColumn(null, "*", "COUNT").count())));
            dataSet = relationalAPI.executeQuery(curQuery, connection);

            while (dataSet.next()) {
               installCount += ((Integer)dataSet.getValue(1)).intValue();
            }
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return installCount;
   }

   public static void setUnrestrictSchedulerData(Properties pro) {
      String unrestrictData = "";

      try {
         DataObject dob = CommonUtil.getPersistence().get("SSPStaleAccountUnrestriction", (Criteria)null);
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

   public static Vector<Properties> getSAMLSSOIdP() {
      Vector<Properties> record = new Vector<>();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMIDPAuthConfig");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Properties pro = new Properties();
               pro.put("AUTH_CONFIG_ID", row.get("AUTH_CONFIG_ID"));
               Long idpAuthenticatorId = (Long)row.get("IDP_AUTHENTICATOR_ID");
               Long authModeBit = (Long)row.get("AUTH_MODE_BIT");
               Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPAuthenticators", "IDP_AUTHENTICATOR_ID"), idpAuthenticatorId, 0);
               DataObject dataObj = CommonUtil.getPersistence().get("ADSIAMIDPAuthenticators", crit);
               if (!dataObj.isEmpty()) {
                  Row r = dataObj.getFirstRow("ADSIAMIDPAuthenticators");
                  pro.put("IDP_AUTHENTICATOR_NAME", r.get("IDP_AUTHENTICATOR"));
               }

               pro.put("AUTH_MODE_NAME", SAMLIDPAuthHandler.getAuthModeNameVsBit(authModeBit));
               record.add(pro);
            }
         }

         out.log(Level.INFO, "IAM IDP Provider Data " + record);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return record;
   }
}
