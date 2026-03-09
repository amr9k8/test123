package com.adventnet.sym.adsm.common.server;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DCConfiguration.DCConfigUtil;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class DomainHandler {
   private static Logger admangLogger = Logger.getLogger("ADMangLogger");
   public static String tableName = "ADSMDomainConfiguration";
   public static String tableDCName = "ADSMDCConfiguration";
   private static Hashtable domainNameVsDNSDomainName = null;
   public static String[] policyNames = new String[]{
      "minPwdAge", "maxPwdAge", "minPwdlength", "pwdHistoryLength", "pwdProperties", "lockoutDuration", "lockoutThreshold"
   };
   public static String[] columnNames = new String[]{
      "MIN_PWD_AGE", "MAX_PWD_AGE", "MIN_PWD_LENGTH", "PWD_HISTORY_LENGTH", "PWD_PROPS", "LOCK_OUT_DURATION", "LOCK_OUT_THRESHOLD"
   };
   public static String[] psoNames = new String[]{
      "msDS-MinimumPasswordAge",
      "msDS-MaximumPasswordAge",
      "msDS-MinimumPasswordLength",
      "msDS-PasswordHistoryLength",
      "msDS-PasswordComplexityEnabled",
      "msDS-LockoutDuration",
      "msDS-LockoutThreshold"
   };
   public static String[] psoColNames = new String[]{
      "MIN_PWD_AGE", "MAX_PWD_AGE", "MIN_PWD_LENGTH", "PWD_HISTORY_LENGTH", "PWD_COMPLEXITY", "LOCK_OUT_DURATION", "LOCK_OUT_THRESHOLD"
   };

   public static Properties getDomainDetails(Properties domainDetails, boolean contextValues) throws Exception {
      NativeError nativeError = new NativeError();
      String userName = "";
      String userDNName = (String)domainDetails.get("USER_DISTINGUISHED_NAME");
      String userDomain = (String)domainDetails.get("DOMAIN_NAME");
      if (userDNName != null) {
         if (userDNName.contains("@")) {
            int pos = userDNName.indexOf(64);
            userName = userDNName.substring(0, pos);
            userDomain = userDNName.substring(pos + 1, userDNName.length());
            domainDetails.put("USER_NAME", userName);
         } else if (userDNName.contains("\\")) {
            int pos = userDNName.indexOf(92);
            userDomain = userDNName.substring(0, pos);
            userName = userDNName.substring(pos + 1, userDNName.length());
            userDNName = userDomain + "\\" + userName;
            domainDetails.put("USER_NAME", userName);
         } else {
            domainDetails.put("USER_NAME", userDNName);
         }
      }

      domainDetails.put("USER_DOMAIN_NAME", userDomain);
      domainDetails.put("SSL", ADSMPersUtil.checkLDAPSSL());
      Properties details = ADHandler.GetDomainDetails(domainDetails, nativeError);
      domainDetails.putAll(details);
      String domainName = (String)domainDetails.get("DOMAIN_NAME");
      Hashtable domainError = nativeError.getError(domainName);
      ArrayList dcs = new ArrayList();
      if (domainError != null) {
         String mess = (String)domainError.get("ERROR_SEVERITY");
         String level = (String)domainError.get("ERROR_MESSAGE");
         if (mess.equals("SEVERE") && contextValues) {
            throw new ADSSPException(level);
         }

         domainDetails.put("MESSAGE", level);
      } else {
         domainDetails.put("MESSAGE", "Success");
      }

      domainDetails.remove("SSL");
      ArrayList dcDetails = (ArrayList)domainDetails.remove("DOMAIN_CONTROLLER_LIST");
      int priorityId = 1;

      for (int i = 0; i < dcDetails.size(); i++) {
         String domainControllerName = (String)dcDetails.get(i);
         Hashtable error = nativeError.getError(domainControllerName);
         Properties p = new Properties();
         p.put("DOMAIN_CONTROLLER_NAME", domainControllerName);
         p.put("DOMAIN_NAME", domainName);
         if (error != null) {
            p.put("MESSAGE", error.get("ERROR_MESSAGE"));
            p.put("PRIORITY_ID", new Long(dcDetails.size() - i + (priorityId - 1)));
         } else {
            p.put("PRIORITY_ID", new Long(priorityId));
            priorityId++;
         }

         dcs.add(p);
      }

      domainDetails.put("DOMAIN_CONTROLLER_LIST", dcs);
      String passWord = (String)domainDetails.get("PASSWORD");
      if (passWord != null) {
         domainDetails.put("PASSWORD", passWord);
      }

      domainDetails.remove("USER_DOMAIN_NAME");
      return domainDetails;
   }

   public static void scheduleUpdate(String domainName, Long scheduleId) {
      try {
         System.out.println("Populating table .............");
         Hashtable props = new Hashtable();
         props.put("SCHEDULE_ID", scheduleId);
         Long time = new Long(System.currentTimeMillis());
         DomainProcess.getInstance().process(time.toString(), domainName, 1L, "scheduleUpdate", props);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static synchronized boolean startDomainDiscovery(boolean forceFully) {
      boolean status = false;

      try {
         Column col = Column.getColumn("ADSMSchedulerStatus", "SCHEDULER_NAME");
         Criteria criteria = new Criteria(col, "DomainDiscovery", 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSMSchedulerStatus", criteria);
         if (dataObj.isEmpty()) {
            Row row = new Row("ADSMSchedulerStatus");
            row.set("SCHEDULER_NAME", "DomainDiscovery");
            row.set("STATUS", "false");
            dataObj.addRow(row);
            CommonUtil.getPersistence().add(dataObj);
            new Thread(new DomainHandler.GetDomains()).start();
            status = true;
         } else {
            Row row = dataObj.getRow("ADSMSchedulerStatus");
            String stat = (String)row.get("STATUS");
            if (stat.equals("false")) {
               if (forceFully) {
                  new Thread(new DomainHandler.GetDomains()).start();
               }

               status = true;
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return status;
   }

   public static ArrayList getConfiguredList(Long loginID) {
      Table baseTable = Table.getTable(tableName);
      Table joinTable = Table.getTable(tableDCName);
      ArrayList ret = new ArrayList();

      try {
         SelectQuery sq = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2);
         sq.addJoin(join);
         Criteria criter = DomainUtil.getCritForLoggedInUser(loginID);
         sq.setCriteria(criter);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObj = CommonUtil.getPersistence().get(sq);
         Iterator it = dataObj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String domainName = (String)r.get("DOMAIN_NAME");
            Properties p = new Properties();
            p.put("DOMAIN_NAME", domainName);
            String uName = (String)r.get("USER_DISTINGUISHED_NAME");
            if (uName == null || uName.equals("")) {
               uName = "-";
            }

            p.put("DEFAULT_NAMING_CONTEXT", r.get("DEFAULT_NAMING_CONTEXT"));
            p.put("USER_DISTINGUISHED_NAME", uName);
            p.put("IS_DEFAULT_DOMAIN", (String)r.get("IS_DEFAULT_DOMAIN"));
            p.put("MESSAGE", (String)r.get("MESSAGE"));
            p.put("DOMAIN_DNS_NAME", (String)r.get("DOMAIN_DNS_NAME"));
            p.put("DOMAIN_FLAT_NAME", (String)r.get("DOMAIN_FLAT_NAME"));
            p.put("DOMAIN_DISPLAY_NAME", (String)r.get("DOMAIN_DISPLAY_NAME"));
            p.put("DOMAIN_NAME", (String)r.get("DOMAIN_NAME"));
            ArrayList dcDetails = new ArrayList();
            String defaultDC = DCConfigUtil.getDCDetails(domainName, dcDetails);
            p.put("DOMAINCONTROLLERS", dcDetails);
            p.put("DOMAIN_CONTROLLER_NAME", defaultDC);
            ret.add(p);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return ret;
   }

   public static ArrayList getForestDomains(String rootDomainNamingContext, Long loginID) {
      ArrayList forestDomains = new ArrayList();

      try {
         Properties logonUserProps = null;
         Table table = Table.getTable(tableName);
         SelectQuery query = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "ROOT_DOMAIN_NAMING_CONTEXT"), rootDomainNamingContext, 0);
         if (ADMPRoleHandler.isAdminUser(loginID)
            && (LicenseManager.getInstance().isFree() && !LicenseManager.getInstance().isFreeTool() || LicenseUtil.getPurchasedDomains() == 1)) {
            criteria = criteria.and(new Criteria(Column.getColumn(tableName, "IS_DEFAULT_DOMAIN"), "true", 0));
         }

         query.setCriteria(criteria);
         String[] props = new String[]{
            "DOMAIN_NAME", "DOMAIN_DISPLAY_NAME", "DOMAIN_DNS_NAME", "DOMAIN_FLAT_NAME", "DEFAULT_NAMING_CONTEXT", "ROOT_DOMAIN_NAMING_CONTEXT"
         };

         for (String string : props) {
            query.addSelectColumn(Column.getColumn(tableName, string));
         }

         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            forestDomains = CommonUtil.getList(dataObj, props, tableName);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return forestDomains;
   }

   public static ArrayList getForestDomainNames(String rootDomainNamingContext, Long loginID) {
      ArrayList forestDomains = new ArrayList();

      try {
         ArrayList forestDomainDetails = getForestDomains(rootDomainNamingContext, loginID);

         for (int i = 0; i < forestDomainDetails.size(); i++) {
            Properties p = (Properties)forestDomainDetails.get(i);
            forestDomains.add((String)p.get("DOMAIN_NAME"));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return forestDomains;
   }

   public static String getDefaultDomain(Long loginId) {
      String domainName = "";

      try {
         Hashtable domains = getDomainsAndOUs(loginId);
         ArrayList domainList = (ArrayList)domains.get("domainList");

         for (int i = 0; i < domainList.size(); i++) {
            Properties domainProps = (Properties)domainList.get(i);
            domainName = domainProps.getProperty("DOMAIN_NAME");
            String defaultDomain = domainProps.getProperty("IS_DEFAULT_DOMAIN");
            if (defaultDomain.equals("true")) {
               break;
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return domainName;
   }

   public static DataObject getDomainObjects(String domainName, Long loginId, String objectType, Criteria crit, boolean sortByName) {
      DataObject objs = null;

      try {
         if ("OU".equalsIgnoreCase(objectType)) {
            Criteria c = new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0);
            if (crit != null) {
               c = c.and(crit);
            }

            SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMOUDetails"));
            query.addSelectColumn(Column.getColumn("ADSMOUDetails", "*"));
            query.setCriteria(c);
            if (sortByName) {
               query.addSortColumn(new SortColumn(Column.getColumn("ADSMOUDetails", "NAME"), true));
            }

            objs = CommonUtil.getPersistence().get(query);
            if (crit == null && objs.isEmpty()) {
               try {
                  DomainAction.addOUs(domainName, loginId, true);
               } catch (ADSSPException var15) {
                  var15.printStackTrace();
               } catch (Exception var16) {
                  var16.printStackTrace();
               }

               objs = CommonUtil.getPersistence().get(query);
            }

            return objs;
         }

         if ("USER".equalsIgnoreCase(objectType)) {
            String userTableName = CommonUtil.getDomainUserTableName(domainName);
            SelectQuery queryx = new SelectQueryImpl(Table.getTable(userTableName));
            queryx.addSelectColumn(Column.getColumn(userTableName, "*"));
            queryx.setCriteria(crit);
            if (sortByName) {
               queryx.addSortColumn(new SortColumn(Column.getColumn(userTableName, "NAME"), true));
            }

            objs = CommonUtil.getPersistence().get(queryx);
            if (crit == null && objs.isEmpty()) {
               try {
                  DomainAction.addUsers(domainName, loginId, true);
               } catch (ADSSPException var13) {
                  var13.printStackTrace();
               } catch (Exception var14) {
                  var14.printStackTrace();
               }

               objs = CommonUtil.getPersistence().get(queryx);
            }

            return objs;
         }

         if ("GROUP".equalsIgnoreCase(objectType)) {
            String groupTableName = CommonUtil.getDomainGroupTableName(domainName);
            SelectQuery queryxx = new SelectQueryImpl(Table.getTable(groupTableName));
            queryxx.addSelectColumn(Column.getColumn(groupTableName, "*"));
            queryxx.setCriteria(crit);
            if (sortByName) {
               queryxx.addSortColumn(new SortColumn(Column.getColumn(groupTableName, "DISPLAY_NAME"), true));
            }

            objs = CommonUtil.getPersistence().get(queryxx);
            if (crit == null && objs.isEmpty()) {
               try {
                  DomainAction.addGroups(domainName, loginId, true);
               } catch (ADSSPException var11) {
                  var11.printStackTrace();
               } catch (Exception var12) {
                  var12.printStackTrace();
               }

               objs = CommonUtil.getPersistence().get(queryxx);
            }

            return objs;
         }

         if ("COMPUTER".equalsIgnoreCase(objectType)) {
            String compTableName = CommonUtil.getDomainComputerTableName(domainName);
            SelectQuery queryxxx = new SelectQueryImpl(Table.getTable(compTableName));
            queryxxx.addSelectColumn(Column.getColumn(compTableName, "*"));
            queryxxx.setCriteria(crit);
            if (sortByName) {
               queryxxx.addSortColumn(new SortColumn(Column.getColumn(compTableName, "NAME"), true));
            }

            objs = CommonUtil.getPersistence().get(queryxxx);
            if (crit == null && objs.isEmpty()) {
               try {
                  DomainAction.addComputers(domainName, loginId, true);
               } catch (ADSSPException var9) {
                  var9.printStackTrace();
               } catch (Exception var10) {
                  var10.printStackTrace();
               }

               objs = CommonUtil.getPersistence().get(queryxxx);
            }

            return objs;
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return objs;
   }

   public static Hashtable getDomainsAndOUs(Long loginId) throws Exception {
      Hashtable domains = new Hashtable();
      Hashtable dnDomainNameMap = new Hashtable();

      try {
         Criteria criteria = null;
         Properties logonUserProps = null;
         if (loginId != null && !ADMPRoleHandler.isADSSPUser(loginId)) {
            logonUserProps = ADAuthHandler.getLoginUserDetails(loginId);
            String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
            criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         } else {
            criteria = DomainUtil.getCriteriaForLicensedDomains();
         }

         DataObject dataObj = CommonUtil.getPersistence().get(tableName, criteria);
         Iterator it = dataObj.getRows(tableName);
         ArrayList domainList = new ArrayList();

         while (it.hasNext()) {
            Properties domainProp = new Properties();
            Row r = (Row)it.next();
            String domainName = (String)r.get("DOMAIN_NAME");
            domainProp.put("DOMAIN_NAME", domainName);
            domainProp.put("DEFAULT_NAMING_CONTEXT", r.get("DEFAULT_NAMING_CONTEXT"));
            domainProp.put("IS_DEFAULT_DOMAIN", r.get("IS_DEFAULT_DOMAIN"));
            domainProp.put("DOMAIN_FLAT_NAME", r.get("DOMAIN_FLAT_NAME"));
            domainProp.put("DOMAIN_DISPLAY_NAME", r.get("DOMAIN_DISPLAY_NAME"));
            dnDomainNameMap.put(r.get("DEFAULT_NAMING_CONTEXT"), domainName);
            String domGenTable = "ADSMDomainGeneralDetails";
            Criteria domGencrit = new Criteria(Column.getColumn(domGenTable, "NAME"), domainName, 0);
            DataObject domGenDObj = CommonUtil.getPersistence().get(domGenTable, domGencrit);
            Row domGenRow = domGenDObj.getFirstRow(domGenTable);
            domainProp.put("OBJECT_GUID", domGenRow.get("OBJECT_GUID"));
            ArrayList ouList = new ArrayList();
            DataObject ouObj = getDomainObjects(domainName, loginId, "OU", null, true);
            if (ouObj != null) {
               Iterator ouIterations = ouObj.getRows("ADSMOUDetails");

               while (ouIterations.hasNext()) {
                  Properties ouProp = new Properties();
                  Row ou = (Row)ouIterations.next();
                  ouProp.put("DISTINGUISHED_NAME", ou.get("DISTINGUISHED_NAME"));
                  ouProp.put("OU_NAME", ou.get("NAME"));
                  ouProp.put("OBJECT_GUID", ou.get("OBJECT_GUID"));
                  ouList.add(ouProp);
                  dnDomainNameMap.put(ou.get("DISTINGUISHED_NAME"), domainName);
               }
            }

            domainProp.put("ouList", ouList);
            domainList.add(domainProp);
         }

         domains.put("domainList", domainList);
      } catch (Exception var20) {
         var20.printStackTrace();
         throw var20;
      }

      domains.put("dnDomainNameMap", dnDomainNameMap);
      return domains;
   }

   public static Hashtable getConfiguredDomains() throws Exception {
      Hashtable domains = new Hashtable();

      try {
         Criteria criteria = null;
         criteria = DomainUtil.getCriteriaForLicensedDomains();
         DataObject dataObj = CommonUtil.getPersistence().get(tableName, criteria);
         Iterator it = dataObj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Properties p = new Properties();
            List columnNames = r.getColumns();

            for (int i = 0; i < columnNames.size(); i++) {
               String columnName = (String)columnNames.get(i);
               if (r.get(columnName) != null) {
                  p.put(columnName, r.get(columnName));
               }
            }

            String encryptedPassword = (String)p.get("PASSWORD");
            if (encryptedPassword != null) {
               p.put("PASSWORD", encryptedPassword);
            }

            String distinguishedName = (String)p.get("DEFAULT_NAMING_CONTEXT");
            domains.put(distinguishedName, p);
         }

         return domains;
      } catch (Exception var9) {
         var9.printStackTrace();
         throw var9;
      }
   }

   public static Properties getConfiguredValues(String domainName, Long loginId) throws Exception {
      return getConfiguredValues(domainName, loginId, null);
   }

   public static Properties getConfiguredValues(String domainName, Long loginId, String oldPassword) throws Exception {
      new Properties();

      Properties p;
      try {
         Column col = Column.getColumn(tableName, "DOMAIN_NAME");
         Criteria criteria = new Criteria(col, domainName, 0);
         DataObject dataObj = CommonUtil.getPersistence().get(tableName, criteria);
         p = CommonUtil.getProperties(dataObj, tableName);
         String encryptedPassword = (String)p.get("PASSWORD");
         if (encryptedPassword != null) {
            p.put("PASSWORD", encryptedPassword);
         }

         p.put("DOMAIN_CONTROLLER_LIST", DCConfigUtil.getDCNames(domainName));
         String userDNName = (String)p.get("USER_DISTINGUISHED_NAME");
         String userDomain = (String)p.get("DOMAIN_NAME");
         if (userDNName != null) {
            if (userDNName.contains("@")) {
               int pos = userDNName.indexOf(64);
               userDomain = userDNName.substring(pos + 1, userDNName.length());
            } else if (userDNName.contains("\\")) {
               int pos = userDNName.indexOf(92);
               userDomain = userDNName.substring(0, pos);
            }
         }

         if (userDomain != null) {
            p.put("USER_DOMAIN_NAME", userDomain);
         }

         String roleId = ADMPUserHandler.getUserCredential(loginId, "ADMP_ROLE_ID");
         if (ADMPRoleHandler.isAdminUser(loginId)) {
            if (!loginId.equals(1L)) {
               String Credential = ADMPUserHandler.getUserCredential(loginId, "USER_CREDENTIAL");
               if (Credential.equalsIgnoreCase("false") && !roleId.equalsIgnoreCase("10000")) {
                  Properties properties = ADAuthHandler.getLoginUserDetails(loginId);
                  p.put("USER_NAME", properties.getProperty("LOGIN_NAME"));
                  p.put("USER_DISTINGUISHED_NAME", properties.getProperty("LOGIN_NAME"));
                  String userDomainName = properties.getProperty("LOGIN_DOMAIN_NAME");
                  Properties properties2 = ADAuthHandler.getDomainDetails(userDomainName, "DOMAIN_NAME");
                  String userDomainFlatName = properties2.getProperty("DOMAIN_FLAT_NAME");
                  p.put("USER_DOMAIN_FLAT_NAME", userDomainFlatName);
                  p.put("USER_DOMAIN_NAME", userDomainFlatName);
                  p.put("USER_DOMAIN_DNS_NAME", getDomainDNSName(userDomainName));
                  p.put("IS_AUTHENTICATION_REQUIRED", "true");
               }
            }
         } else {
            String Credential = ADMPUserHandler.getUserCredential(loginId, "USER_CREDENTIAL");
            if (Credential.equalsIgnoreCase("false") && !roleId.equalsIgnoreCase("10000")) {
               Properties properties = ADAuthHandler.getLoginUserDetails(loginId);
               p.put("USER_NAME", properties.getProperty("LOGIN_NAME"));
               p.put("USER_DISTINGUISHED_NAME", properties.getProperty("LOGIN_NAME"));
               p.put("USER_DOMAIN_NAME", domainName);
               if (oldPassword != null) {
                  p.put("PASSWORD", oldPassword);
               }
            }
         }

         p.put("SSL", ADSMPersUtil.checkLDAPSSL());
         p.put("NEED_DN", "false");
      } catch (Exception var16) {
         var16.printStackTrace();
         throw var16;
      }

      admangLogger.log(Level.INFO, "Debug User Domain Name passed .... : " + p.get("USER_DOMAIN_NAME"));
      return p;
   }

   public static Properties getUnAuthenticatedDomainDetails(String domainName, String columnName) throws Exception {
      new Properties();

      try {
         Column col = Column.getColumn(tableName, columnName);
         Criteria criteria = new Criteria(col, domainName, 0);
         DataObject dataObj = CommonUtil.getPersistence().get(tableName, criteria);
         Properties p = CommonUtil.getProperties(dataObj, tableName);
         String encryptedPassword = (String)p.get("PASSWORD");
         if (encryptedPassword != null) {
            p.put("PASSWORD", encryptedPassword);
         }

         p.put("DOMAIN_CONTROLLER_LIST", DCConfigUtil.getDCNames(p.getProperty("DOMAIN_NAME")));
         String userDNName = (String)p.get("USER_DISTINGUISHED_NAME");
         String userDomain = (String)p.get("DOMAIN_NAME");
         if (userDNName != null) {
            if (userDNName.contains("@")) {
               int pos = userDNName.indexOf(64);
               userDomain = userDNName.substring(pos + 1, userDNName.length());
            } else if (userDNName.contains("\\")) {
               int pos = userDNName.indexOf(92);
               userDomain = userDNName.substring(0, pos);
            }
         }

         p.put("USER_DOMAIN_NAME", userDomain);
         p.put("SSL", ADSMPersUtil.checkLDAPSSL());
         return p;
      } catch (Exception var10) {
         var10.printStackTrace();
         throw var10;
      }
   }

   public static Properties getConfiguredValuesForModify(String domainName) throws Exception {
      new Properties();

      try {
         Column col = Column.getColumn(tableName, "DOMAIN_NAME");
         Criteria criteria = new Criteria(col, domainName, 0);
         DataObject dataObj = CommonUtil.getPersistence().get(tableName, criteria);
         Properties p = CommonUtil.getProperties(dataObj, tableName);
         String encryptedPassword = (String)p.get("PASSWORD");
         if (encryptedPassword != null) {
            p.put("PASSWORD", encryptedPassword);
         }

         p.put("DOMAIN_CONTROLLER_LIST", DCConfigUtil.getDCNames(domainName));
         String userDNName = (String)p.get("USER_DISTINGUISHED_NAME");
         String userDomain = (String)p.get("DOMAIN_NAME");
         if (userDNName != null) {
            if (userDNName.contains("@")) {
               int pos = userDNName.indexOf(64);
               userDomain = userDNName.substring(pos + 1, userDNName.length());
            } else if (userDNName.contains("\\")) {
               int pos = userDNName.indexOf(92);
               userDomain = userDNName.substring(0, pos);
            }
         }

         p.put("USER_DOMAIN_NAME", userDomain);
         p.put("SSL", ADSMPersUtil.checkLDAPSSL());
         return p;
      } catch (Exception var9) {
         var9.printStackTrace();
         throw var9;
      }
   }

   public static Properties getPolicies(String domainName, Long loginId) {
      Properties p = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainPolicies", "DOMAIN_NAME"), domainName, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSMDomainPolicies", crit);
         if (obj.isEmpty()) {
            DomainAction.addPolicies(domainName, loginId);
            obj = CommonUtil.getPersistence().get("ADSMDomainPolicies", crit);
         }

         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("ADSMDomainPolicies");

            for (int i = 0; i < policyNames.length; i++) {
               p.put(policyNames[i], r.get(columnNames[i]));
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return p;
   }

   public static ArrayList getPSObjects(String domainName) {
      ArrayList psoList = new ArrayList();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainPSObjects", "DOMAIN_NAME"), domainName, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSMDomainPSObjects", crit);
         admangLogger.log(Level.INFO, "The data object for PSObject is " + dataObj);
         if (dataObj != null) {
            psoList = CommonUtil.getList(dataObj, "ADSMDomainPSObjects");
            admangLogger.log(Level.INFO, "the PSO Object List is " + psoList);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return psoList;
   }

   public static Hashtable getPSOProp(String domainName, String resultantPSO, String[] properties) {
      Hashtable prop = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainPSObjects", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSMDomainPSObjects", "PSO_DIS_NAME"), resultantPSO, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("ADSMDomainPSObjects", crit);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("ADSMDomainPSObjects");

            for (String property : properties) {
               prop.put(property, r.get(property));
            }
         } else {
            admangLogger.log(
               Level.INFO,
               "The specified PSO object ["
                  + resultantPSO
                  + "] is not in the table ADSMDomainPSObjects.\nReason: Domain Policies not refreshed recently or the credentials under Domain Settings doesn't have enough permissions to read PSO from Active Directory."
            );
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return prop;
   }

   public static String getDefaultNamingContext(String domainName) {
      return getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
   }

   public static String getDomainName(String defaultNamingContext) {
      return getDomainName("DEFAULT_NAMING_CONTEXT", defaultNamingContext);
   }

   public static String getDomainName(Long loginID) {
      return getDomainName(loginID, "LOGIN_ID");
   }

   public static String getDomainName(Long loginID, String column) {
      Connection connection = null;
      DataSet dataSet = null;
      String domainName = null;

      try {
         Table baseTable = Table.getTable("AaaLogin");
         Table joinTable = Table.getTable(tableName);
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"DOMAINNAME"}, new String[]{"DOMAIN_NAME"}, 2);
         query.addJoin(join);
         query.addSelectColumn(Column.getColumn(tableName, "DOMAIN_NAME"));
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", column), loginID, 0);
         query.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            domainName = (String)dataSet.getValue("DOMAIN_NAME");
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var18) {
            var18.printStackTrace();
         }
      }

      return domainName;
   }

   public static String getDomainData(String columnName, String columnValue, String requiredColumn) {
      String retValue = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", columnName), columnValue, 0, false);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSMDomainConfiguration", crit);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSMDomainConfiguration");
            retValue = (String)r.get(requiredColumn);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return retValue;
   }

   public static String getDomainName(String columnName, String columnValue) {
      return getDomainData(columnName, columnValue, new String("DOMAIN_NAME"));
   }

   public static Properties getSelectedDomain(Long loginId) {
      Properties p = new Properties();
      Table baseTable = Table.getTable(tableName);
      Table joinTable = Table.getTable(tableDCName);

      try {
         SelectQueryImpl sq = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2);
         sq.addJoin(join);
         Criteria crit = new Criteria(Column.getColumn(tableDCName, "PRIORITY_ID"), new Long(1L), 0);
         Criteria criter = null;
         Properties logonUserProps = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
         if (ADMPRoleHandler.isAdminUser(loginId) && domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
            criter = new Criteria(Column.getColumn(tableName, "IS_DEFAULT_DOMAIN"), "true", 0);
         } else {
            criter = crit.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
         }

         sq.setCriteria(criter);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObj = CommonUtil.getPersistence().get(sq);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getRow(tableName);
            domainName = (String)r.get("DOMAIN_NAME");
            p.put("DOMAIN_NAME", domainName);
            p.put("DOMAIN_DNS_NAME", (String)r.get("DOMAIN_DNS_NAME"));
            p.put("DOMAIN_FLAT_NAME", (String)r.get("DOMAIN_FLAT_NAME"));
            p.put("DOMAIN_DISPLAY_NAME", (String)r.get("DOMAIN_DISPLAY_NAME"));
            p.put("DEFAULT_NAMING_CONTEXT", (String)r.get("DEFAULT_NAMING_CONTEXT"));
            p.put("ROOT_DOMAIN_NAMING_CONTEXT", (String)r.get("ROOT_DOMAIN_NAMING_CONTEXT"));
            p.put("IS_DEFAULT_DOMAIN", (String)r.get("IS_DEFAULT_DOMAIN"));
            p.put("DOMAIN_CONTROLLER_NAME", DCConfigUtil.getFirstDC(domainName));
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return p;
   }

   public static ArrayList getDomainList() {
      return getDomainList(true);
   }

   public static ArrayList getDomainList(boolean includeLicense) {
      ArrayList domainList = new ArrayList();

      try {
         Criteria criter = includeLicense ? DomainUtil.getCriteriaForLicensedDomains() : null;
         DataObject dataObject = CommonUtil.getPersistence().get("ADSMDomainConfiguration", criter);
         domainList = CommonUtil.getList(dataObject, new String[]{"DOMAIN_NAME"}, "ADSMDomainConfiguration");
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return domainList;
   }

   public static String getDomainDNSName(String domainName) {
      String domainDNSName = null;

      try {
         if (domainNameVsDNSDomainName == null) {
            domainNameVsDNSDomainName = new Hashtable();
         }

         if (domainNameVsDNSDomainName.get(domainName) == null) {
            Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), "", 1);
            DataObject obj = CommonUtil.getPersistence().get("ADSMDomainConfiguration", crit);
            Iterator it = obj.getRows("ADSMDomainConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               domainNameVsDNSDomainName.put(r.get("DOMAIN_NAME"), r.get("DOMAIN_DNS_NAME"));
            }
         }

         domainDNSName = (String)domainNameVsDNSDomainName.get(domainName);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return domainDNSName;
   }

   public static String getDefaultDomain() {
      String domainName = "";

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "IS_DEFAULT_DOMAIN"), "true", 0);
         DataObject obj = CommonUtil.getPersistence().get(tableName, criteria);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow(tableName);
            domainName = (String)r.get("DOMAIN_NAME");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return domainName;
   }

   public static Properties getPSOProp(String domainName, String psoName) {
      Properties prop = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainPSObjects", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(Column.getColumn("ADSMDomainPSObjects", "PSO_DIS_NAME"), psoName, 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSMDomainPSObjects", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("ADSMDomainPSObjects");

            for (int i = 0; i < policyNames.length; i++) {
               String policyName = policyNames[i];
               String columnName = psoColNames[i];
               String columnType = r.getColumnType(columnName);
               String columnValue;
               if (columnType.equalsIgnoreCase("bigint")) {
                  columnValue = new String();
                  Long maxPwdAge = -1L * (Long)r.get(columnName);
                  if ((Long)r.get(columnName) == Long.MIN_VALUE) {
                     maxPwdAge = 0L;
                     columnValue = maxPwdAge.toString();
                  } else if (maxPwdAge != Long.MIN_VALUE) {
                     maxPwdAge = maxPwdAge / 10000L;
                  }

                  ArrayList list = new ArrayList<>(
                     Arrays.asList("${adssp.common.text.days}", "${adssp.common.text.hours}", "${adssp.common.text.minutes}", "${adssp.common.text.seconds}")
                  );
                  ArrayList<Long> dateList = new ArrayList<>();
                  dateList.add(maxPwdAge / 86400000L);
                  dateList.add(maxPwdAge / 3600000L % 24L);
                  dateList.add(maxPwdAge / 60000L % 60L);
                  dateList.add(maxPwdAge / 1000L % 60L);

                  for (int j = 0; j < list.size(); j++) {
                     if (dateList.get(j) != 0L) {
                        columnValue = columnValue + Long.toString(dateList.get(j)) + " " + list.get(j) + " ";
                     }
                  }
               } else if (columnType.equalsIgnoreCase("integer")) {
                  columnValue = Integer.toString((Integer)r.get(columnName));
               } else {
                  columnValue = (String)r.get(columnName);
               }

               prop.setProperty(policyName, columnValue);
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return prop;
   }

   public static JSONObject getDomainDetails(String domainName) {
      JSONObject domainDetails = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), domainName, 0, false);
         criteria = criteria.or(Column.getColumn(tableName, "DOMAIN_FLAT_NAME"), domainName, 0, false);
         criteria = criteria.or(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0, false);
         DataObject dataObj = CommonUtil.getPersistence().get(tableName, criteria);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow(tableName);

            for (String col : row.getColumns()) {
               domainDetails.put(col, row.get(col));
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return domainDetails;
   }

   public static String getDefaultDomainName() {
      String domainName = "";

      try {
         Long loggedOnLoginId = AuthUtil.getUserCredential().getLoginId();
         if (!ADMPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            domainName = getDomainName(loggedOnLoginId);
         } else {
            Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"), "true", 0, false);
            DataObject obj = CommonUtil.getPersistence().get("ADSMDomainConfiguration", crit);
            Row r = obj.getFirstRow("ADSMDomainConfiguration");
            domainName = (String)r.get("DOMAIN_NAME");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return domainName;
   }

   public static Properties getDomainCredentialValues(String domainDNSName) {
      Properties p = new Properties();

      try {
         domainDNSName = getDomainDNSName(domainDNSName) != null ? getDomainDNSName(domainDNSName) : domainDNSName;
         String domainName = getDomainName("DOMAIN_DNS_NAME", domainDNSName);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), domainDNSName, 0, false);
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         Column c1 = new Column(tableName, "*");
         Column c2 = new Column(tableDCName, "*");
         ArrayList colList = new ArrayList();
         colList.add(c1);
         colList.add(c2);
         sq.addSelectColumns(colList);
         sq.setCriteria(criteria);
         Join join1 = new Join(tableName, tableDCName, new String[]{"DOMAIN_CONTROLLER_ID"}, new String[]{"DOMAIN_CONTROLLER_ID"}, 1);
         sq.addJoin(join1);
         DataObject dataObj = CommonUtil.getPersistence().get(sq);
         Row r = dataObj.getRow(tableName);
         List columnNames = r.getColumns();

         for (int i = 0; i < columnNames.size(); i++) {
            String columnName = (String)columnNames.get(i);
            if (r.get(columnName) != null) {
               p.put(columnName, r.get(columnName));
            }
         }

         if (p.getProperty("IS_AUTHENTICATION_REQUIRED").equalsIgnoreCase("true")) {
            String encryptedPassword = (String)p.get("PASSWORD");
            if (encryptedPassword != null) {
               p.put("PASSWORD", encryptedPassword);
            }

            String userName = (String)p.get("USER_NAME");
            p.put("USER_DISTINGUISHED_NAME", userName);
            int backSlashindex = userName.indexOf("\\");
            int atIndex = userName.indexOf("@");
            if (backSlashindex != -1) {
               userName = userName.substring(backSlashindex + 1);
            } else if (atIndex != -1) {
               userName = userName.substring(0, atIndex);
            }

            p.put("USER_NAME", userName);
         } else {
            p.put("USER_NAME", "****");
            p.put("USER_DISTINGUISHED_NAME", "****");
            p.put("PASSWORD", "****");
         }

         p.put("DOMAIN_CONTROLLER_LIST", DCConfigUtil.getDCNames(domainName));
         String userDomain = (String)p.get("DOMAIN_NAME");
         p.put("USER_DOMAIN_NAME", userDomain);
         p.put("SSL", "false");
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return p;
   }

   static class GetDomains implements Runnable {
      @Override
      public void run() {
         try {
            ADHandler.getValidDomains();
            Column col = Column.getColumn("ADSMSchedulerStatus", "SCHEDULER_NAME");
            Criteria criteria = new Criteria(col, "DomainDiscovery", 0);
            DataObject dataObj = CommonUtil.getPersistence().get("ADSMSchedulerStatus", criteria);
            Row row = new Row("ADSMSchedulerStatus");
            row.set("SCHEDULER_NAME", "DomainDiscovery");
            row.set("STATUS", "true");
            if (dataObj.isEmpty()) {
               dataObj.addRow(row);
               CommonUtil.getPersistence().add(dataObj);
            } else {
               dataObj.updateRow(row);
               CommonUtil.getPersistence().update(dataObj);
            }

            if (PersistenceInitializer.isColdStart()) {
               Long time = new Long(System.currentTimeMillis());
               ADSMPersUtil.updateSyMParameter("INSTALL_TIME", time.toString());
            }
         } catch (Exception var6) {
            var6.printStackTrace();
         }
      }
   }
}
