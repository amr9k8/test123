package com.manageengine.adssp.server.domain;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeError;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.admin.VPNSettingsHandler;
import com.manageengine.adssp.server.api.idmf.IDMApplicationsDataProviderImpl;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import com.manageengine.adssp.server.configuration.autoenrollment.csv.CSVEnrollmentSchedulerHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentSchedulerHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.SmartCardConfigHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.domain.dcconfiguration.DCConfigUtil;
import com.manageengine.adssp.server.domain.process.DomainProcess;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.scheduler.MDMSchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.sso.NTLMHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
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
import org.json.JSONArray;
import org.json.JSONObject;

public class DomainHandler implements DomainConstants {
   private static Logger admangLogger = Logger.getLogger("ADMangLogger");
   private static String tableDCName = "ADSMDCConfiguration";
   private static Hashtable domainNameVsDNSDomainName = null;
   private static Object syncObj = new Object();
   private static final Logger LOGGER = Logger.getLogger(DomainHandler.class.getName());
   public static final String[] DEFAULT_DOMAIN_TABLE_COLUMNS = new String[]{
      "DOMAIN_NAME", "DOMAIN_DISPLAY_NAME", "DOMAIN_DNS_NAME", "DOMAIN_FLAT_NAME", "DEFAULT_NAMING_CONTEXT", "ROOT_DOMAIN_NAMING_CONTEXT"
   };

   public static String getDefaultNamingContext(String domainName) {
      return getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
   }

   public static String getDomainName(String defaultNamingContext) {
      return getDomainName("DEFAULT_NAMING_CONTEXT", defaultNamingContext);
   }

   public static String getDomainName(String columnName, String columnValue) {
      return getDomainData(columnName, columnValue, "DOMAIN_NAME");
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
         Table joinTable = Table.getTable("ADSMDomainConfiguration");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"DOMAINNAME"}, new String[]{"DOMAIN_NAME"}, 2);
         query.addJoin(join);
         query.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"));
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", column), loginID, 0);
         query.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            domainName = (String)dataSet.getValue("DOMAIN_NAME");
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainName::" + var19.getMessage(), (Throwable)var19);
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var18) {
            LOGGER.log(Level.SEVERE, ":: Exception in the getDomainName ::" + var18.getMessage(), (Throwable)var18);
         }
      }

      return domainName;
   }

   public static String getDomainData(String columnName, String columnValue, String requiredColumn) {
      try {
         if ("DOMAIN_NAME".equalsIgnoreCase(columnName) && "localusers.domain".equalsIgnoreCase(columnValue)) {
            return "localusers.domain";
         } else {
            Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", columnName), columnValue, 0, false);
            return (String)DBUtil.getColumnValue("ADSMDomainConfiguration", requiredColumn, crit, PersistenceFactory.SSPPersistenceBean.Cached);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainData ::" + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static String getDomainGUID(String domainName) {
      String retValue = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainGeneralDetails", "NAME"), domainName, 0, false);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainGeneralDetails", crit);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSMDomainGeneralDetails");
            retValue = (String)r.get("OBJECT_GUID");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainGUID ::" + var5.getMessage(), (Throwable)var5);
      }

      return retValue;
   }

   public static JSONObject getConfiguredDomains() throws Exception {
      JSONObject domains = new JSONObject();

      try {
         Criteria criteria = null;
         criteria = DomainUtil.getCriteriaForLicensedDomains();
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", criteria);
         Iterator it = dataObj.getRows("ADSMDomainConfiguration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            JSONObject p = new JSONObject();
            List columnNames = r.getColumns();

            for (int i = 0; i < columnNames.size(); i++) {
               String columnName = (String)columnNames.get(i);
               if (r.get(columnName) != null) {
                  p.put(columnName, r.get(columnName));
               }
            }

            String encryptedPassword = p.optString("PASSWORD", null);
            if (encryptedPassword != null) {
               p.put("PASSWORD", encryptedPassword);
            }

            String distinguishedName = p.optString("DEFAULT_NAMING_CONTEXT", null);
            if (distinguishedName != null) {
               domains.put(distinguishedName, p);
            }
         }

         return domains;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getConfiguredDomains ::" + var9.getMessage(), (Throwable)var9);
         throw var9;
      }
   }

   public static JSONObject getDomainsAndOUs(Long loginId, boolean getOus) throws Exception {
      return getDomainsAndOUs(loginId, getOus, null);
   }

   public static JSONObject getDomainsAndOUs(Long loginId, boolean getOus, String selectedDomainName) throws Exception {
      JSONObject domains = new JSONObject();
      JSONObject dnDomainNameMap = new JSONObject();

      try {
         Criteria criteria = null;
         Properties logonUserProps = null;
         if (loginId != null && !ADSSPRoleHandler.isADSSPUser(loginId)) {
            logonUserProps = ADAuthHandler.getLoginUserDetails(loginId);
            String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
            criteria = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0);
         } else if (selectedDomainName != null && selectedDomainName.trim().length() > 0) {
            criteria = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), selectedDomainName, 0);
         } else {
            criteria = DomainUtil.getCriteriaForLicensedDomains();
         }

         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", criteria);
         Iterator it = dataObj.getRows("ADSMDomainConfiguration");
         JSONArray domainList = new JSONArray();

         while (it.hasNext()) {
            JSONObject domainProp = new JSONObject();
            Row r = (Row)it.next();
            String domainName = (String)r.get("DOMAIN_NAME");
            domainProp.put("DOMAIN_NAME", domainName);
            domainProp.put("DEFAULT_NAMING_CONTEXT", r.get("DEFAULT_NAMING_CONTEXT"));
            domainProp.put("IS_DEFAULT_DOMAIN", r.get("IS_DEFAULT_DOMAIN"));
            domainProp.put("DOMAIN_FLAT_NAME", r.get("DOMAIN_FLAT_NAME"));
            domainProp.put("DOMAIN_DISPLAY_NAME", r.get("DOMAIN_DISPLAY_NAME"));
            dnDomainNameMap.put((String)r.get("DEFAULT_NAMING_CONTEXT"), domainName);
            String domGenTable = "ADSMDomainGeneralDetails";
            Criteria domGencrit = new Criteria(Column.getColumn(domGenTable, "NAME"), domainName, 0);
            DataObject domGenDObj = CommonUtil.getPersistence(new boolean[0]).get(domGenTable, domGencrit);
            Row domGenRow = domGenDObj.getFirstRow(domGenTable);
            domainProp.put("OBJECT_GUID", domGenRow.get("OBJECT_GUID"));
            if (getOus) {
               JSONArray ouList = new JSONArray();
               DataObject ouObj = getDomainObjects(domainName, loginId, "OU", null, true);
               if (ouObj != null) {
                  Iterator ouIterations = ouObj.getRows("ADSMOUDetails");

                  while (ouIterations.hasNext()) {
                     JSONObject ouProp = new JSONObject();
                     Row ou = (Row)ouIterations.next();
                     ouProp.put("DISTINGUISHED_NAME", ou.get("DISTINGUISHED_NAME"));
                     ouProp.put("OU_NAME", ou.get("NAME"));
                     ouProp.put("OBJECT_GUID", ou.get("OBJECT_GUID"));
                     ouList.put(ouProp);
                     dnDomainNameMap.put((String)ou.get("DISTINGUISHED_NAME"), domainName);
                  }
               }

               domainProp.put("ouList", ouList);
            }

            domainList.put(domainProp);
         }

         domains.put("domainList", domainList);
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainsAndOUs::" + var22.getMessage(), (Throwable)var22);
         throw var22;
      }

      domains.put("dnDomainNameMap", dnDomainNameMap);
      return domains;
   }

   public static DataObject getDomainObjects(String domainName, Long loginId, String objectType, Criteria crit) {
      return getDomainObjects(domainName, loginId, objectType, crit, false);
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

            objs = CommonUtil.getPersistence(new boolean[0]).get(query);
            if (crit == null && objs.isEmpty()) {
               try {
                  DomainOperations.addOUs(domainName, loginId, true);
               } catch (ADSSPException var15) {
                  LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects ::" + var15.getMessage(), (Throwable)var15);
               } catch (Exception var16) {
                  LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects ::" + var16.getMessage(), (Throwable)var16);
               }

               objs = CommonUtil.getPersistence(new boolean[0]).get(query);
            }

            return objs;
         }

         if ("USER".equalsIgnoreCase(objectType)) {
            String userTableName = DomainUtil.getDomainUserTableName(domainName);
            SelectQuery queryx = new SelectQueryImpl(Table.getTable(userTableName));
            queryx.addSelectColumn(Column.getColumn(userTableName, "*"));
            queryx.setCriteria(crit);
            if (sortByName) {
               queryx.addSortColumn(new SortColumn(Column.getColumn(userTableName, "NAME"), true));
            }

            objs = CommonUtil.getPersistence(new boolean[0]).get(queryx);
            if (crit == null && objs.isEmpty()) {
               try {
                  DomainOperations.addUsers(domainName, loginId, true);
               } catch (ADSSPException var13) {
                  LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects::" + var13.getMessage(), (Throwable)var13);
               } catch (Exception var14) {
                  LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects::" + var14.getMessage(), (Throwable)var14);
               }

               objs = CommonUtil.getPersistence(new boolean[0]).get(queryx);
            }

            return objs;
         }

         if ("GROUP".equalsIgnoreCase(objectType)) {
            String groupTableName = DomainUtil.getDomainGroupTableName(domainName);
            SelectQuery queryxx = new SelectQueryImpl(Table.getTable(groupTableName));
            queryxx.addSelectColumn(Column.getColumn(groupTableName, "*"));
            queryxx.setCriteria(crit);
            if (sortByName) {
               queryxx.addSortColumn(new SortColumn(Column.getColumn(groupTableName, "DISPLAY_NAME"), true));
            }

            objs = CommonUtil.getPersistence(new boolean[0]).get(queryxx);
            if (crit == null && objs.isEmpty()) {
               try {
                  DomainOperations.addGroups(domainName, loginId, true);
               } catch (ADSSPException var11) {
                  LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects ::" + var11.getMessage(), (Throwable)var11);
               } catch (Exception var12) {
                  LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects::" + var12.getMessage(), (Throwable)var12);
               }

               objs = CommonUtil.getPersistence(new boolean[0]).get(queryxx);
            }

            return objs;
         }

         if ("COMPUTER".equalsIgnoreCase(objectType)) {
            String compTableName = DomainUtil.getDomainComputerTableName(domainName);
            SelectQuery queryxxx = new SelectQueryImpl(Table.getTable(compTableName));
            queryxxx.addSelectColumn(Column.getColumn(compTableName, "*"));
            queryxxx.setCriteria(crit);
            if (sortByName) {
               queryxxx.addSortColumn(new SortColumn(Column.getColumn(compTableName, "NAME"), true));
            }

            objs = CommonUtil.getPersistence(new boolean[0]).get(queryxxx);
            if (crit == null && objs.isEmpty()) {
               try {
                  DomainOperations.addComputers(domainName, loginId, true);
               } catch (ADSSPException var9) {
                  LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects::" + var9.getMessage(), (Throwable)var9);
               } catch (Exception var10) {
                  LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects::" + var10.getMessage(), (Throwable)var10);
               }

               objs = CommonUtil.getPersistence(new boolean[0]).get(queryxxx);
            }

            return objs;
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainObjects::" + var17.getMessage(), (Throwable)var17);
      }

      return objs;
   }

   public static Properties getConfiguredValues(String domainName, Long loginId) throws Exception {
      return getConfiguredValues(domainName, loginId, null);
   }

   public static Properties getConfiguredValues(String domainName, Long loginId, String oldPassword) throws Exception {
      Properties p = new Properties();

      try {
         if (domainName != null) {
            Column col = Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME");
            Criteria criteria = new Criteria(col, domainName, 0);
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", criteria);
            DBUtil.getRowData(dataObj, "ADSMDomainConfiguration", p);
         }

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

         if (ADSSPRoleHandler.isAdminUser(loginId)) {
            if (!loginId.equals(1L)) {
               String Credential = ADSSPUserHandler.getUserCredential(loginId, "USER_CREDENTIAL");
               String roleId = ADSSPUserHandler.getUserCredential(loginId, "ADMP_ROLE_ID");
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
            String Credential = ADSSPUserHandler.getUserCredential(loginId, "USER_CREDENTIAL");
            if (Credential.equalsIgnoreCase("false")) {
               Properties properties = ADAuthHandler.getLoginUserDetails(loginId);
               p.put("USER_NAME", properties.getProperty("LOGIN_NAME"));
               p.put("USER_DISTINGUISHED_NAME", properties.getProperty("LOGIN_NAME"));
               p.put("USER_DOMAIN_NAME", domainName);
               if (oldPassword != null) {
                  p.put("PASSWORD", oldPassword);
               }
            }
         }

         p.put("SSL", ADSSPPersUtil.checkLDAPSSL());
         p.put("NEED_DN", "false");
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getConfiguredValues::" + var13.getMessage(), (Throwable)var13);
         throw var13;
      }

      admangLogger.log(Level.INFO, "Debug User Domain Name passed .... : " + p.get("USER_DOMAIN_NAME"));
      return p;
   }

   public static String getDomainDNSName(String domainName) {
      String domainDNSName = null;

      try {
         if (domainNameVsDNSDomainName == null) {
            domainNameVsDNSDomainName = new Hashtable();
         }

         if (domainNameVsDNSDomainName.get(domainName) == null) {
            Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), "", 1);
            DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", crit);
            Iterator it = obj.getRows("ADSMDomainConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               domainNameVsDNSDomainName.put(r.get("DOMAIN_NAME"), r.get("DOMAIN_DNS_NAME"));
            }
         }

         domainDNSName = (String)domainNameVsDNSDomainName.get(domainName);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainDNSName::" + var6.getMessage(), (Throwable)var6);
      }

      return domainDNSName;
   }

   public static JSONObject getPolicies(String domainName, Long loginId) {
      JSONObject p = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainPolicies", "DOMAIN_NAME"), domainName, 0);
         DataObject obj = CommonUtil.getCachedPersistence().get("ADSMDomainPolicies", crit);
         if (obj.isEmpty()) {
            DomainOperations.addPolicies(domainName, loginId);
            obj = CommonUtil.getCachedPersistence().get("ADSMDomainPolicies", crit);
         }

         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("ADSMDomainPolicies");

            for (int i = 0; i < DomainConstants.PWD_POLICY_ATTRIB_LIST.length; i++) {
               p.put(DomainConstants.PWD_POLICY_ATTRIB_LIST[i], r.get(DomainConstants.PWD_POLICY_COLUMN_NAMES[i]));
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getPolicies::" + var7.getMessage(), (Throwable)var7);
      }

      return p;
   }

   public static ArrayList getPSObjects(String domainName) {
      ArrayList psoList = new ArrayList();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainPSObjects", "DOMAIN_NAME"), domainName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainPSObjects", crit);
         admangLogger.log(Level.INFO, "The data object for PSObject is " + dataObj);
         if (dataObj != null) {
            psoList = DBUtil.getTableData(dataObj, "ADSMDomainPSObjects");
            admangLogger.log(Level.INFO, "the PSO Object List is " + psoList);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getPSObjects::" + var4.getMessage(), (Throwable)var4);
      }

      return psoList;
   }

   public static void removeLocalUserDomain() throws Exception {
      try {
         Long localUserPolicyId = PolicyHandler.getLocalUserPolicyID();
         String domainName = "localusers.domain";
         CSVEnrollmentSchedulerHandler.deleteScheduler(new JSONArray().put(localUserPolicyId));
         MFAUtil.clearMFABackUpCodeDetails(domainName);
         ADSSPUserHandler.deleteDomainADSSPusers(domainName);
         MFAConfigurationHandler.removeAuthConfiguration(localUserPolicyId);
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), null, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), localUserPolicyId, 0));
         DBUtil.getPersistence().delete(crit);
         crit = new Criteria(new Column("AgentComputerDetails", "DOMAIN_NAME"), null, 0, false);
         crit = crit.and(new Criteria(new Column("AgentComputerDetails", "WORKGROUP_NAME"), null, 1, false));
         DBUtil.getPersistenceLite().delete(crit);
         crit = new Criteria(new Column("ADMPUsersRoleMapping", "LOGIN_ID"), TechnicianUtil.getDefaultAdminLoginId(), 0, false);
         Long defaultAdminUniqueId = (Long)DBUtil.getColumnValue("ADMPUsersRoleMapping", "UNIQUE_ID", crit);
         crit = new Criteria(new Column("SSPDirectoryPermissions", "DIRECTORY_NAME"), domainName, 0, false);
         crit = crit.and(new Criteria(new Column("SSPDirectoryPermissions", "USER_PERMISSION_UNIQUE_ID"), defaultAdminUniqueId, 1, false));
         DBUtil.getPersistenceLite().delete(crit);
         PolicyHandler.fetchLocalUserPolicyId();
         AgentSchedulerHandler.setCustomPropValue("OFFLINE_MFA", MFAConfigurationHandler.isMFAEnabledForAnyPolicy("OFFLINE_LOGIN", "MACHINE", null));
         AgentSchedulerHandler.setCustomPropValue("WINDOWS_LOGON_TFA", MFAConfigurationHandler.isMFAEnabledForAnyPolicy("LOGON", "MACHINE", null));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "DomainHandler:: removeLocalUserDomain :: exception while remove local user domain " + var4.getMessage(), (Throwable)var4);
         throw new Exception(var4.getMessage());
      }
   }

   public static Properties getUnAuthenticatedDomainDetails(String domainName, String columnName) throws Exception {
      Properties p = new Properties();

      try {
         Column col = Column.getColumn("ADSMDomainConfiguration", columnName);
         Criteria criteria = new Criteria(col, domainName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", criteria);
         DBUtil.getRowData(dataObj, "ADSMDomainConfiguration", p);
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
         p.put("SSL", ADSSPPersUtil.checkLDAPSSL());
         return p;
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getUnAuthenticatedDomainDetails::" + var10.getMessage(), (Throwable)var10);
         throw var10;
      }
   }

   public static synchronized boolean startDomainDiscovery() {
      return startDomainDiscovery(false);
   }

   public static synchronized boolean startDomainDiscovery(boolean forceFully) {
      boolean status = false;

      try {
         Column col = Column.getColumn("ADSMSchedulerStatus", "SCHEDULER_NAME");
         Criteria criteria = new Criteria(col, "DomainDiscovery", 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMSchedulerStatus", criteria);
         if (dataObj.isEmpty()) {
            Row row = new Row("ADSMSchedulerStatus");
            row.set("SCHEDULER_NAME", "DomainDiscovery");
            row.set("STATUS", "false");
            dataObj.addRow(row);
            CommonUtil.getPersistence(new boolean[0]).add(dataObj);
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
         LOGGER.log(Level.SEVERE, ":: Exception in the startDomainDiscovery::" + var7.getMessage(), (Throwable)var7);
      }

      return status;
   }

   public static ArrayList getConfiguredList(Long loginID) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      Table baseTable = Table.getTable("ADSMDomainConfiguration");
      Table joinTable = Table.getTable(tableDCName);
      ArrayList ret = new ArrayList();

      try {
         SelectQuery sq = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2);
         sq.addJoin(join);
         Criteria criter = DomainUtil.getCritForLoggedInUser(loginID);
         sq.setCriteria(criter);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         Iterator it = dataObj.getRows("ADSMDomainConfiguration");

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
            JSONArray errors = new JSONArray();

            for (int i = 0; i < dcDetails.size(); i++) {
               Properties dcProp = (Properties)dcDetails.get(i);
               if (!"null".equalsIgnoreCase((String)dcProp.get("MESSAGE")) && !"Success".equalsIgnoreCase((String)dcProp.get("MESSAGE"))) {
                  JSONObject errMsgs = new JSONObject();
                  errMsgs.put("ERR_MSG", (String)dcProp.get("DCS") + " - " + rb.getString((String)dcProp.get("MESSAGE")));
                  errors.put(errMsgs);
               }
            }

            p.put("DOMAINCONTROLLERS", dcDetails);
            p.put("ERRORS", errors);
            p.put("DCSIZE", dcDetails.size() > 1);
            p.put("DOMAIN_CONTROLLER_NAME", defaultDC);
            if (errors.length() > 0) {
               p.put("ERROR_MESSAGE", errors.getJSONObject(0).get("ERR_MSG"));
            } else {
               if (!"adssp.common.text.success".equalsIgnoreCase((String)r.get("MESSAGE"))) {
                  JSONObject errMsgs = new JSONObject();
                  errMsgs.put(
                     "ERR_MSG",
                     rb.getString("adssp.layout.domain_setting.view_domains.text_for_domain_msg")
                        .replace("{0}", rb.getString((String)r.get("DOMAIN_NAME")))
                        .replace("{1}", rb.getString((String)r.get("MESSAGE")))
                  );
                  errors.put(errMsgs);
               }

               p.put("ERROR_MESSAGE", (String)r.get("MESSAGE"));
            }

            ret.add(p);
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getConfiguredList::" + var20.getMessage(), (Throwable)var20);
      }

      return ret;
   }

   public static boolean setDefaultDomain(String domainName, boolean... flags) throws Exception {
      try {
         Column col = Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME");
         Criteria criteria = new Criteria(col, domainName, 0);
         DataObject dataObj = CommonUtil.getPersistence(flags).get("ADSMDomainConfiguration", criteria);
         Row r = dataObj.getRow("ADSMDomainConfiguration");
         r.set("IS_DEFAULT_DOMAIN", "true");
         dataObj.updateRow(r);
         CommonUtil.getPersistence(flags).update(dataObj);
         updateOtherDomainDefaultStatus(domainName, "false", flags);
         return true;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setDefaultDomain::" + var6.getMessage(), (Throwable)var6);
         return false;
      }
   }

   public static void updateOtherDomainDefaultStatus(String domainName, String status, boolean... flags) {
      try {
         DataObject dataObj = getDefaultDomainDO(domainName);
         Iterator it = dataObj.getRows("ADSMDomainConfiguration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            r.set("IS_DEFAULT_DOMAIN", status);
            dataObj.updateRow(r);
         }

         CommonUtil.getPersistence(flags).update(dataObj);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateOtherDomainDefaultStatus::" + var6.getMessage(), (Throwable)var6);
      }
   }

   private static DataObject getDefaultDomainDO(String domainName) {
      DataObject dataObj = null;

      try {
         Table table = Table.getTable("ADSMDomainConfiguration");
         Column col1 = Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN");
         Criteria criteria = new Criteria(col1, "true", 0);
         Column domainCol = Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME");
         Criteria domainCriteria = new Criteria(domainCol, domainName, 1);
         Criteria res = criteria.and(domainCriteria);
         SelectQueryImpl query = new SelectQueryImpl(table);
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.setCriteria(res);
         dataObj = CommonUtil.getPersistence(new boolean[0]).get(query);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDefaultDomainDO::" + var9.getMessage(), (Throwable)var9);
      }

      return dataObj;
   }

   public static boolean deleteDomain(String domainName) throws Exception {
      boolean status = true;
      synchronized (syncObj) {
         SmartCardConfigHandler.deleteAllSmartCardForDomain(domainName);
         PolicyHandler.deletePolicyScheduler(domainName);
         PPEHandler.deleteAllDictsForDomain(domainName);
         SoonToExpireHandler.deleteSTEPScheduler(domainName);
         MDMSchedulerHandler.deleteMDMSchedulers(domainName);
         LogonAgentSchedulerHandler.deleteLogonAgentSchedulers(domainName);
         CSVEnrollmentSchedulerHandler.deleteScheduler(domainName);
         MFAUtil.clearMFABackUpCodeDetails(domainName);
         String key = Long.toString(System.currentTimeMillis());
         DomainProcess.getInstance().set(key, domainName, "delete");
         ADSSPUserHandler.deleteDomainADSSPusers(domainName);
         DomainOperations.deleteDomainDatas(domainName);
         UserUtil.removeUsersCache(domainName);
         MFAUtil.clearMFATrustDetails(domainName, new String[0], false);
         DomainProcess.getInstance().finished(key, domainName);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", (Criteria)null);
         if (!dataObj.isEmpty()
            && dataObj.getRow("ADSMDomainConfiguration", new Criteria(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"), "true", 0)) == null) {
            Row r = dataObj.getFirstRow("ADSMDomainConfiguration");
            domainName = (String)r.get("DOMAIN_NAME");
            setDefaultDomain(domainName);
         }

         int noOfDomainstoShow = DomainUtil.getDropDownDomains().length();
         if ("true".equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("selectDomainOption"))) {
            noOfDomainstoShow--;
         }

         if (noOfDomainstoShow == 0) {
            String defaultDomainName = getDefaultDomain();
            if (!defaultDomainName.isEmpty()) {
               DomainUtil.addUpdateLogonDomains(defaultDomainName, new String[]{"MOBILE_DISPLAY_STATUS", "DISPLAY_STATUS"}, new int[]{1, 1});
            }
         }

         NTLMHandler.deleteDomainNTLMConf(domainName);
         NTLMHandler.checkAndDisableSSO();
         DirectorySearchHandler.checkAndDisableSearchProfile(1L);
         new IDMApplicationsDataProviderImpl().checkAndDisableUnassignedConf();
         new IDMApplicationsDataProviderImpl().deleteADPwdSyncConfiguration(domainName);
         AgentSchedulerHandler.setCustomPropValue("OFFLINE_MFA", MFAConfigurationHandler.isMFAEnabledForAnyPolicy("OFFLINE_LOGIN", "MACHINE", null));
         AgentSchedulerHandler.setCustomPropValue("WINDOWS_LOGON_TFA", MFAConfigurationHandler.isMFAEnabledForAnyPolicy("LOGON", "MACHINE", null));
         return status;
      }
   }

   public static void updateDomain(String domainName, Long loginId, JSONArray selectedUpdates) throws Exception {
      Hashtable props = new Hashtable();
      ArrayList updates = new ArrayList();

      for (int i = 0; i < selectedUpdates.length(); i++) {
         updates.add(selectedUpdates.get(i));
      }

      props.put("actionList", updates);
      Long time = new Long(System.currentTimeMillis());
      DomainProcess.getInstance().process(time.toString(), domainName, loginId, "update", props);
   }

   public static void scheduleUpdate(String domainName, Long scheduleId) {
      try {
         Hashtable props = new Hashtable();
         props.put("SCHEDULE_ID", scheduleId);
         Long time = System.currentTimeMillis();
         DomainProcess.getInstance().process(time.toString(), domainName, 1L, "scheduleUpdate", props);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the scheduleUpdate::" + var4.getMessage(), (Throwable)var4);
      }
   }

   public static void updateDomainConfigParam(String domainName, String columnName, String columnValue) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("ADSMDomainConfiguration");
            r.set(columnName, columnValue);
            obj.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(obj);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateDomainConfigParam::" + var6.getMessage(), (Throwable)var6);
      }
   }

   public static boolean updateDomainDetails(Properties domainDetails, boolean... flags) throws Exception {
      boolean status = true;
      domainDetails = getDomainDetails(domainDetails, true);
      String domainName = domainDetails.getProperty("DOMAIN_NAME");
      Column col = Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME");
      Criteria criteria = new Criteria(col, domainName, 0);
      DataObject dataObj = CommonUtil.getPersistence(flags).get("ADSMDomainConfiguration", criteria);
      DCConfigUtil.deleteDCDetails(domainName);
      return addUpdateDomains(domainDetails, dataObj, "update", flags);
   }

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
      domainDetails.put("SSL", ADSSPPersUtil.checkLDAPSSL());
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
         domainDetails.put("MESSAGE", "adssp.common.text.success");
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

   private static synchronized boolean addUpdateDomains(Properties domainDetails, DataObject dataObj, String operation, boolean... flags) throws Exception {
      boolean status = true;
      ArrayList dcDetails = (ArrayList)domainDetails.remove("DOMAIN_CONTROLLER_LIST");
      String domainName = domainDetails.getProperty("DOMAIN_NAME");

      try {
         Row row = new Row("ADSMDomainConfiguration");

         for (int j = 0; j < dcDetails.size(); j++) {
            Row dcRow = new Row(tableDCName);
            Properties dconList = (Properties)dcDetails.get(j);
            Long priorityId = (Long)dconList.get("PRIORITY_ID");
            if (priorityId == 1L) {
               domainDetails.put("DOMAIN_CONTROLLER_ID", dcRow.get("DOMAIN_CONTROLLER_ID"));
               com.adventnet.sym.adsm.common.server.util.CommonUtil.updateRow(row, domainDetails);
               if (operation.equals("add")) {
                  dataObj.addRow(row);
               } else {
                  dataObj.updateRow(row);
               }
            }

            com.adventnet.sym.adsm.common.server.util.CommonUtil.updateRow(dcRow, dconList);
            dataObj.addRow(dcRow);
         }

         CommonUtil.getPersistence(flags).update(dataObj);
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMDCConfiguration"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMDCConfiguration", "DOMAIN_CONTROLLER_NAME"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainName, 0));
         DerivedColumn dc = new DerivedColumn("DOMAIN_CONTROLLER_NAME", selectQuery);
         dc.setDataType("NCHAR");
         Criteria crit = new Criteria(Column.getColumn("SSPPolicyDCMapping", "DC_NAME"), dc, 9);
         selectQuery = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0));
         dc = new DerivedColumn("POLICY_ID", selectQuery);
         dc.setDataType("BIGINT");
         Criteria crit2 = new Criteria(Column.getColumn("SSPPolicyDCMapping", "POLICY_ID"), dc, 8);
         CommonUtil.getPersistence(new boolean[0]).delete(crit.and(crit2));
      } catch (Exception var12) {
         status = false;
         LOGGER.log(Level.SEVERE, ":: Exception in the addUpdateDomains::" + var12.getMessage(), (Throwable)var12);
      }

      return status;
   }

   public static boolean addDomainDetails(Properties domainDetails, boolean... flags) throws Exception {
      boolean status = true;

      try {
         addDomain(domainDetails, true, flags);
      } catch (ADSSPException var4) {
         admangLogger.log(Level.INFO, var4.getMessage());
         throw new ADSSPException(var4.getMessage());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the addDomainDetails::" + var5.getMessage(), (Throwable)var5);
         status = false;
      }

      return status;
   }

   public static void addDomain(String domainName, ArrayList domainControllerName) {
      admangLogger.log(Level.INFO, " Add Domains called from Native..... " + domainName + " and the DC : " + domainControllerName);
      if (domainName != null && domainControllerName != null) {
         Properties p = new Properties();
         p.put("DOMAIN_NAME", domainName);
         p.put("DOMAIN_CONTROLLER_LIST", domainControllerName);
         p.put("IS_AUTHENTICATION_REQUIRED", "false");
         if (getSelectedDomain(1L).size() > 0) {
            p.put("IS_DEFAULT_DOMAIN", "false");
         } else {
            p.put("IS_DEFAULT_DOMAIN", "true");
         }

         try {
            addDomain(p, false);
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, ":: Exception in the addDomain::" + var4.getMessage(), (Throwable)var4);
         }
      }
   }

   public static synchronized void addDomain(Properties domainDetails, boolean contextValues, boolean... flags) throws Exception {
      String domainName = domainDetails.getProperty("DOMAIN_NAME");
      DomainUtil.restrictZohoDomain(domainName);
      ArrayList dcList = (ArrayList)domainDetails.get("DOMAIN_CONTROLLER_LIST");
      if (!checkNoOfDomains()) {
         throw new ADSSPException("adssp.login.common.error.exception_occured");
      } else {
         boolean caseSensitivity = false;
         Column col = Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME");
         Criteria crit = new Criteria(col, domainName, 0, caseSensitivity);
         Criteria criter = crit.or(new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DNS_NAME"), domainName, 0, caseSensitivity));
         Criteria criteria = criter.or(new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_FLAT_NAME"), domainName, 0, caseSensitivity));
         DataObject dataObj = CommonUtil.getPersistence(flags).get("ADSMDomainConfiguration", criteria);
         if (dataObj.isEmpty()) {
            domainDetails = getDomainDetails(domainDetails, contextValues);
            domainDetails.put("DOMAIN_DISPLAY_NAME", (String)domainDetails.get("DOMAIN_FLAT_NAME"));
            if (!isDomainDataFetchable(domainName, domainDetails, dcList)) {
               throw new ADSSPException("adssp.login.common.error.exception_adding_domain");
            } else {
               dataObj = CommonUtil.getPersistence(flags).constructDataObject();
               if (addUpdateDomains(domainDetails, dataObj, "add", flags)) {
                  DomainUtil.addUpdateLogonDomains(domainName, new String[]{"MOBILE_DISPLAY_STATUS", "DISPLAY_STATUS"}, new int[]{1, 1});
                  if (createDomainTables(domainName)) {
                     Properties prop = DomainOperations.addDomainGeneralDetails(domainName);
                     addDefaultSecAttributes(domainName);
                     PolicyHandler.addDefaultPolicy(prop);
                     SchedulerHandler.populateDashBoardScheduler(domainName, 1L);
                     LogonAgentSchedulerHandler.populateLogonAgentSchedulers(domainName);
                     MDMSchedulerHandler.populateMDMSchedulers(domainName);
                     populateTable(domainName);
                     DirectorySearchHandler.updateDefaultSearchDomainAndPolicy(1L);
                     VPNSettingsHandler.addCCUConfiguration(domainName);
                  } else {
                     String[] tables = new String[]{
                        DomainUtil.getDomainUserTableName(domainName),
                        DomainUtil.getDomainGroupTableName(domainName),
                        DomainUtil.getDomainComputerTableName(domainName)
                     };

                     for (String tableName : tables) {
                        if (DBUtil.isTablePresentInDB(tableName)) {
                           CommonUtil.getPersistence(new boolean[0]).dropTable(tableName);
                        }
                     }

                     DBUtil.delete(criteria);
                     throw new ADSSPException("adssp.login.common.error.exception_adding_domain");
                  }
               } else {
                  throw new ADSSPException("adssp.login.common.error.exception_adding_domain");
               }
            }
         } else {
            throw new ADSSPException("adssp.domain.common.error.exception_domain_exist");
         }
      }
   }

   private static boolean checkNoOfDomains() throws Exception {
      synchronized (syncObj) {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", (Row)null);
         ArrayList domainList = DBUtil.getTableData(dataObject, "ADSMDomainConfiguration", new String[]{"DOMAIN_NAME"});
         int no = LicenseUtil.getPurchasedDomains();
         if (domainList.size() >= no) {
            if (LicenseManager.getInstance().isTrial()) {
               throw new ADSSPException("adssp.login.common.error.trial_license_exceeded");
            }

            if (LicenseManager.getInstance().isFree() && !LicenseManager.getInstance().isFreeTool()) {
               if (domainList.size() == 1) {
                  throw new ADSSPException("adssp.login.common.error.free_license_exceeded");
               }

               if (domainList.size() >= 2) {
                  throw new ADSSPException("adssp.login.common.error.cannot_add_more_domains");
               }
            } else if (LicenseManager.getInstance().isRegistered()) {
               throw new ADSSPException("adssp.login.common.error.license_limit_exceeded", new Object[]{no});
            }
         }

         return true;
      }
   }

   public static Properties getSelectedDomain(Long loginId) {
      Properties p = new Properties();
      Table baseTable = Table.getTable("ADSMDomainConfiguration");
      Table joinTable = Table.getTable(tableDCName);

      try {
         SelectQueryImpl sq = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2);
         sq.addJoin(join);
         Criteria crit = new Criteria(Column.getColumn(tableDCName, "PRIORITY_ID"), new Long(1L), 0);
         Criteria criter = null;
         Properties logonUserProps = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
         if (ADSSPRoleHandler.isAdminUser(loginId) && domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
            criter = new Criteria(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"), "true", 0);
         } else {
            criter = crit.and(new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0));
         }

         sq.setCriteria(criter);
         sq.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getRow("ADSMDomainConfiguration");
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
         LOGGER.log(Level.SEVERE, ":: Exception in the getSelectedDomain::" + var12.getMessage(), (Throwable)var12);
      }

      return p;
   }

   public static String getDefaultDomain() {
      String domainName = "";

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"), "true", 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", criteria);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("ADSMDomainConfiguration");
            domainName = (String)r.get("DOMAIN_NAME");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDefaultDomain::" + var4.getMessage(), (Throwable)var4);
      }

      return domainName;
   }

   public static String getDefaultDomain(Long loginId) {
      String domainName = "";

      try {
         JSONObject domains = getDomainsAndOUs(loginId, false);
         JSONArray domainList = domains.optJSONArray("domainList");

         for (int i = 0; i < domainList.length(); i++) {
            JSONObject domainProps = domainList.optJSONObject(i);
            if (domainProps != null) {
               domainName = domainProps.optString("DOMAIN_NAME");
               String defaultDomain = domainProps.optString("IS_DEFAULT_DOMAIN");
               if (defaultDomain.equals("true")) {
                  break;
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDefaultDomain::" + var7.getMessage(), (Throwable)var7);
      }

      return domainName;
   }

   public static String getDefaultDomainName() {
      try {
         Credential credential = AuthUtil.getUserCredential();
         Long loggedOnLoginId = credential != null ? credential.getLoginId() : 1L;
         return !ADSSPRoleHandler.isADSSPUser(loggedOnLoginId) ? getDomainName(loggedOnLoginId) : getDefaultDomain();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, ":: Exception in the ::" + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   public static ArrayList<String> getAllowedDomainList(Long loginId) {
      String domainName = "";
      ArrayList<String> allowedDomainList = new ArrayList<>();

      try {
         JSONObject domains = getDomainsAndOUs(loginId, false);
         JSONArray domainList = domains.optJSONArray("domainList");

         for (int i = 0; i < domainList.length(); i++) {
            JSONObject domainProps = domainList.optJSONObject(i);
            if (domainProps != null) {
               domainName = domainProps.optString("DOMAIN_NAME");
               allowedDomainList.add(domainName);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getAllowedDomainList::" + var7.getMessage(), (Throwable)var7);
      }

      return allowedDomainList;
   }

   public static boolean createDomainTables(String domainName) {
      try {
         String[] tables = new String[]{
            DomainUtil.getDomainUserTableName(domainName), DomainUtil.getDomainGroupTableName(domainName), DomainUtil.getDomainComputerTableName(domainName)
         };
         String[][] columns = new String[][]{DomainListener.userColumns, DomainListener.groupColumns, DomainListener.computerColumns};
         String[][] desc = new String[][]{DomainListener.userDesc, DomainListener.groupDesc, DomainListener.computerDesc};
         String[][] dataType = new String[][]{DomainListener.userDataType, DomainListener.groupDataType, DomainListener.computerDataType};
         int[][] len = new int[][]{DomainListener.userLen, DomainListener.groupLen, DomainListener.computerLen};
         boolean[][] nullable = new boolean[][]{DomainListener.userNullable, DomainListener.groupNullable, DomainListener.computerNullable};

         for (int j = 0; j < tables.length; j++) {
            String tableName = tables[j];
            if (DBUtil.isTablePresentInDB(tableName)) {
               DBUtil.dropTable(tableName);
            }

            TableDefinition tableDef = new TableDefinition();
            tableDef.setTableName(tableName);

            for (int i = 0; i < columns[j].length; i++) {
               ColumnDefinition coldef = new ColumnDefinition();
               coldef.setColumnName(columns[j][i]);
               coldef.setDescription(desc[j][i]);
               coldef.setDataType(dataType[j][i]);
               if (len[j][i] != -1) {
                  coldef.setMaxLength(len[j][i]);
               }

               if (columns[j][i].equalsIgnoreCase("DOMAIN_NAME")) {
                  coldef.setDefaultValue(domainName);
               }

               if (coldef.getDefaultValue() != null && dataType[j][i] == "BIGINT") {
                  coldef.setDefaultValue(0L);
               }

               coldef.setNullable(nullable[j][i]);
               tableDef.addColumnDefinition(coldef);
            }

            PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
            pkDef.setName(tableName + "_PK");
            pkDef.addColumnName("OBJECT_GUID");
            pkDef.setTableName(tableName);
            tableDef.setPrimaryKey(pkDef);
            if (j == 0) {
               IndexDefinition iDef = new IndexDefinition();
               iDef.addColumn("SAM_ACCOUNT_NAME");
               String indexName = "SAMIndex" + tableName;
               if (indexName.length() > 60) {
                  indexName = indexName.substring(0, 59);
               }

               iDef.setName(indexName);
               tableDef.addIndex(iDef);
            }

            CommonUtil.getPersistence(new boolean[0]).createTable("adssp", tableDef);
         }

         return true;
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in the createDomainTables::" + var13.getMessage(), (Throwable)var13);
         return false;
      }
   }

   public static boolean isDomainExist(String domainName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0);
         DataObject dataobject = CommonUtil.getCachedPersistence().get("ADSMDomainConfiguration", criteria);
         if (dataobject.isEmpty()) {
            return false;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, ":: Exception in the isDomainExists::" + var3.getMessage(), (Throwable)var3);
      }

      return true;
   }

   public static boolean isDomainExists() {
      try {
         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", (Criteria)null);
         if (dataobject.isEmpty()) {
            return false;
         }
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, ":: Exception in the isDomainExists::" + var1.getMessage(), (Throwable)var1);
      }

      return true;
   }

   public static void addDefaultSecAttributes(String domainName) {
      try {
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPSecondaryAttributes", (Criteria)null);
         Long order = 1L;
         int i = 0;

         for (int var8 = 0; var8 < DomainConstants.DEF_SECONDARY_ATTRIBUTES.length; var8++) {
            Row r = new Row("SSPSecondaryAttributes");
            r.set("DOMAIN_NAME", domainName);
            if (DomainConstants.DEF_SECONDARY_ATTRIBUTES[var8].equalsIgnoreCase("mail")) {
               r.set("ATTRIBUTE_TYPE", "MAIL");
               r.set("ORDER_ID", 1L);
            } else {
               r.set("ATTRIBUTE_TYPE", "MOBILE");
               Long var5 = order;
               order = order + 1L;
               r.set("ORDER_ID", var5);
            }

            r.set("ATTRIBUTE_NAME", DomainConstants.DEF_SECONDARY_ATTRIBUTES[var8]);
            r.set("IS_ENABLED", true);
            r.set("IS_PREDEFINED", true);
            obj.addRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(obj);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the addDefaultSecAttributes::" + var7.getMessage(), (Throwable)var7);
      }
   }

   public static boolean populateTable(String domainName) {
      try {
         Long time = new Long(System.currentTimeMillis());
         DomainProcess.getInstance().process(time.toString(), domainName, 1L, "add", null);
         return true;
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, ":: Exception in the populateTable::" + var2.getMessage(), (Throwable)var2);
         return false;
      }
   }

   public static boolean isDomainDataFetchable(String domainName, Properties dDetails, ArrayList dcList) {
      boolean isFetchable = false;

      try {
         Properties details = new Properties();
         details.put("MESSAGE", dDetails.get("MESSAGE"));
         details.put("DOMAIN_FUNCTIONAL_LEVEL", dDetails.get("DOMAIN_FUNCTIONAL_LEVEL"));
         if (dDetails.get("USER_DOMAIN_FLAT_NAME") != null) {
            details.put("USER_DOMAIN_FLAT_NAME", dDetails.get("USER_DOMAIN_FLAT_NAME"));
         }

         details.put("IS_AUTHENTICATION_REQUIRED", dDetails.get("IS_AUTHENTICATION_REQUIRED"));
         if (dDetails.get("USER_DISTINGUISHED_NAME") != null) {
            details.put("USER_DISTINGUISHED_NAME", dDetails.get("USER_DISTINGUISHED_NAME"));
         }

         details.put("DOMAIN_FLAT_NAME", dDetails.get("DOMAIN_FLAT_NAME"));
         details.put("ROOT_DOMAIN_NAMING_CONTEXT", dDetails.get("ROOT_DOMAIN_NAMING_CONTEXT"));
         details.put("DOMAIN_DNS_NAME", dDetails.get("DOMAIN_DNS_NAME"));
         details.put("SSL", ADSSPPersUtil.checkLDAPSSL());
         details.put("IS_DEFAULT_DOMAIN", dDetails.get("IS_DEFAULT_DOMAIN"));
         details.put("CONFIGURATION_NAMING_CONTEXT", dDetails.get("CONFIGURATION_NAMING_CONTEXT"));
         details.put("USER_DOMAIN_DNS_NAME", dDetails.get("USER_DOMAIN_DNS_NAME"));
         details.put("DOMAIN_NAME", dDetails.get("DOMAIN_NAME"));
         details.put("DOMAIN_DISPLAY_NAME", dDetails.get("DOMAIN_DISPLAY_NAME"));
         details.put("SCHEMA_NAMING_CONTEXT", dDetails.get("SCHEMA_NAMING_CONTEXT"));
         details.put("DOMAIN_CONTROLLER_LIST", dcList);
         details.put("NEED_DN", false);
         details.put("USER_DOMAIN_NAME", dDetails.get("DOMAIN_DNS_NAME"));
         if (dDetails.get("USER_NAME") != null) {
            details.put("USER_NAME", dDetails.get("USER_NAME"));
         }

         if (dDetails.get("PASSWORD") != null) {
            details.put("PASSWORD", dDetails.get("PASSWORD"));
         }

         details.put("DEFAULT_NAMING_CONTEXT", dDetails.get("DEFAULT_NAMING_CONTEXT"));
         ArrayList attributeList = new ArrayList();
         attributeList.add("objectSID");
         attributeList.add("objectGUID");
         attributeList.add("distinguishedName");
         attributeList.add("canonicalName");
         new ArrayList();
         String distinguishedName = (String)dDetails.get("DEFAULT_NAMING_CONTEXT");
         ArrayList domainPropsList = ADHandler.getObjectsWithOutListener(
            details, StringUtil.escapeDN(distinguishedName), attributeList, "(objectClass=domainDNS)"
         );
         if (domainPropsList != null && !domainPropsList.isEmpty()) {
            Properties properties = (Properties)domainPropsList.get(0);
            ArrayList sidList = (ArrayList)properties.get("objectSID");
            ArrayList guidList = (ArrayList)properties.get("objectGUID");
            ArrayList dnList = (ArrayList)properties.get("distinguishedName");
            ArrayList canonList = (ArrayList)properties.get("canonicalName");
            if (sidList == null || sidList.isEmpty()) {
               isFetchable = false;
            } else if (guidList == null || guidList.isEmpty()) {
               isFetchable = false;
            } else if (dnList == null || dnList.isEmpty()) {
               isFetchable = false;
            } else if (canonList != null && !canonList.isEmpty()) {
               isFetchable = true;
            } else {
               isFetchable = false;
            }
         } else {
            isFetchable = false;
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in the isDomainDataFetchable::" + var13.getMessage(), (Throwable)var13);
      }

      return isFetchable;
   }

   public static long getPSOProp(String domainName, String resultantPSO, String property) {
      long value = -1L;

      try {
         Hashtable prop = getPSOProp(domainName, resultantPSO, new String[]{property});
         if (prop.containsKey(property)) {
            value = (Long)prop.get(property);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getPSOProp::" + var6.getMessage(), (Throwable)var6);
      }

      return value;
   }

   public static Hashtable getPSOProp(String domainName, String resultantPSO, String[] properties) {
      Hashtable prop = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainPSObjects", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSMDomainPSObjects", "PSO_DIS_NAME"), resultantPSO, 0));
         DataObject dataObj = CommonUtil.getCachedPersistence().get("ADSMDomainPSObjects", crit);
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
         LOGGER.log(Level.SEVERE, ":: Exception in the getPSOProp::" + var11.getMessage(), (Throwable)var11);
      }

      return prop;
   }

   public static JSONObject getCSVDirectoryData() {
      JSONObject csvData = new JSONObject();
      csvData.put("CSV_DIRECTORY_ENABLED", ADSSPPersUtil.getSymParamInBool("IS_LOCAL_USER_FEATURE_ENABLED"));
      csvData.put("SHOW_CSV_DIRECTORY", ADSSPRoleHandler.isDefaultAdmin());
      return csvData;
   }

   public static ArrayList getDomainList() {
      return getDomainList(true);
   }

   public static ArrayList getDomainList(boolean includeLicense) {
      ArrayList domainList = new ArrayList();

      try {
         Criteria criter = includeLicense ? DomainUtil.getCriteriaForLicensedDomains() : null;
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", criter);
         domainList = DBUtil.getTableData(dataObject, "ADSMDomainConfiguration", new String[]{"DOMAIN_NAME"});
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainList::" + var4.getMessage(), (Throwable)var4);
      }

      return domainList;
   }

   public static ArrayList getForestDomains(String rootDomainNamingContext, Long loginID) {
      return getForestDomains(rootDomainNamingContext, loginID, DEFAULT_DOMAIN_TABLE_COLUMNS);
   }

   public static ArrayList getForestDomains(String rootDomainNamingContext, Long loginID, String[] selectedColums) {
      ArrayList forestDomains = new ArrayList();

      try {
         Properties logonUserProps = null;
         Table table = Table.getTable("ADSMDomainConfiguration");
         SelectQuery query = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(Column.getColumn("ADSMDomainConfiguration", "ROOT_DOMAIN_NAMING_CONTEXT"), rootDomainNamingContext, 0);
         if (ADSSPRoleHandler.isAdminUser(loginID) && LicenseUtil.getPurchasedDomains() == 1) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"), "true", 0));
         }

         query.setCriteria(criteria);

         for (String column : selectedColums) {
            query.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", column));
         }

         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!dataObj.isEmpty()) {
            forestDomains = DBUtil.getTableData(dataObj, "ADSMDomainConfiguration", selectedColums);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getForestDomains::" + var12.getMessage(), (Throwable)var12);
      }

      return forestDomains;
   }

   public static JSONArray getDomainListObject() {
      return getDomainListObject(null);
   }

   public static JSONArray getDomainListObject(String selectedDomainName) {
      JSONArray configuredDomains = new JSONArray();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         new JSONObject();
         JSONObject domainOuList;
         if (selectedDomainName != null) {
            domainOuList = getDomainsAndOUs(loginId, false, selectedDomainName);
         } else {
            domainOuList = getDomainsAndOUs(loginId, false);
         }

         JSONArray domainList = (JSONArray)domainOuList.get("domainList");

         for (int i = 0; i < domainList.length(); i++) {
            JSONObject domainProp = (JSONObject)domainList.get(i);
            domainProp.put("CLIENT_VALUE", (String)domainProp.get("DOMAIN_DISPLAY_NAME"));
            domainProp.put("SERVER_VALUE", domainProp.get("DOMAIN_NAME"));
            configuredDomains.put(domainProp);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainListObject::" + var7.getMessage(), (Throwable)var7);
      }

      return configuredDomains;
   }

   public static ArrayList<String> getDomainNameList(Boolean includeForestDomains) {
      ArrayList<String> configuredDomainNameList = new ArrayList<>();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         if (!ADSSPRoleHandler.isADSSPUser(loginId) && includeForestDomains) {
            Properties logonUserProps = ADAuthHandler.getLoginUserDetails(loginId);
            String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
            configuredDomainNameList = getForestDomainNameList(domainName);
         } else {
            JSONObject domainOuList = getDomainsAndOUs(loginId, false);
            JSONArray domainList = (JSONArray)domainOuList.get("domainList");

            for (int i = 0; i < domainList.length(); i++) {
               JSONObject domainProp = (JSONObject)domainList.get(i);
               configuredDomainNameList.add(domainProp.optString("DOMAIN_NAME", null));
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainNameList::" + var7.getMessage(), (Throwable)var7);
      }

      return configuredDomainNameList;
   }

   public static ArrayList getForestDomainNameList(String domainName) {
      ArrayList<String> forestDomainNameList = new ArrayList<>();
      String rootDomainNamingcontext = getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
      ArrayList domainNameList = getForestDomains(rootDomainNamingcontext, AuthUtil.getUserCredential().getLoginId());

      for (int i = 0; i < domainNameList.size(); i++) {
         Properties prop = (Properties)domainNameList.get(i);
         forestDomainNameList.add(prop.getProperty("DOMAIN_NAME"));
      }

      return forestDomainNameList;
   }

   public static JSONArray getForestDomainListObject(String rootDomainNamingContext, Long loginID) {
      JSONArray configuredDomains = new JSONArray();

      try {
         ArrayList domainList = getForestDomains(rootDomainNamingContext, loginID);

         for (int i = 0; i < domainList.size(); i++) {
            Properties domainProp = (Properties)domainList.get(i);
            domainProp.put("CLIENT_VALUE", (String)domainProp.get("DOMAIN_DISPLAY_NAME"));
            domainProp.put("SERVER_VALUE", domainProp.get("DOMAIN_NAME"));
            configuredDomains.put(domainProp);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getForestDomainListObject::" + var6.getMessage(), (Throwable)var6);
      }

      return configuredDomains;
   }

   public static Properties getPSOProp(String domainName, String psoName) {
      Properties prop = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainPSObjects", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(Column.getColumn("ADSMDomainPSObjects", "PSO_DIS_NAME"), psoName, 0);
         DataObject dObj = CommonUtil.getCachedPersistence().get("ADSMDomainPSObjects", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("ADSMDomainPSObjects");

            for (int i = 0; i < DomainConstants.PWD_POLICY_ATTRIB_LIST.length; i++) {
               String policyName = DomainConstants.PWD_POLICY_ATTRIB_LIST[i];
               String columnName = DomainConstants.PSO_COLUMN_NAMES[i];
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
         LOGGER.log(Level.SEVERE, ":: Exception in the getPSOProp::" + var15.getMessage(), (Throwable)var15);
      }

      return prop;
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
         LOGGER.log(Level.SEVERE, ":: Exception in the getForestDomainNames::" + var6.getMessage(), (Throwable)var6);
      }

      return forestDomains;
   }

   public static ArrayList getForestDomainNames() {
      ArrayList domainsList = new ArrayList();
      Credential cred = AuthUtil.getUserCredential();
      if (cred != null) {
         Long loggedOnLoginId = cred.getLoginId();
         String loggedInDomainName = getDomainName(loggedOnLoginId);
         if (loggedInDomainName != null) {
            return getForestDomainNames(getDomainData("DOMAIN_NAME", loggedInDomainName, "ROOT_DOMAIN_NAMING_CONTEXT"), loggedOnLoginId);
         }
      }

      return domainsList;
   }

   public static ArrayList getForestDomainNames(String domainName) {
      ArrayList domainsList = new ArrayList();

      try {
         Properties domainProperties = getConfiguredValues(domainName, new Long(1L));
         String rootDomainDN = (String)domainProperties.get("ROOT_DOMAIN_NAMING_CONTEXT");
         domainsList = getForestDomains(rootDomainDN, new Long(1L));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getForestDomainNames::" + var4.getMessage(), (Throwable)var4);
      }

      return domainsList;
   }

   public static JSONObject getDomainDetails(String domainName) {
      JSONObject domainDetails = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DNS_NAME"), domainName, 0, false);
         criteria = criteria.or(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_FLAT_NAME"), domainName, 0, false);
         criteria = criteria.or(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", criteria);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("ADSMDomainConfiguration");

            for (String col : row.getColumns()) {
               domainDetails.put(col, row.get(col));
            }
         }
      } catch (Exception var81) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainDetails::" + var81.getMessage(), (Throwable)var81);
      }

      return domainDetails;
   }

   public static String getDomainNameFromPolicyId(Long policyId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("PolicyConfiguration", criteria);
         if (!dataObject.isEmpty()) {
            return (String)dataObject.getFirstRow("PolicyConfiguration").get("DOMAIN_NAME");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDomainNameFromPolicyId::" + var3.getMessage(), (Throwable)var3);
      }

      return null;
   }

   public static JSONObject updateDomainCredential(JSONArray domainsList) throws Exception {
      JSONObject responseObject = new JSONObject();
      JSONObject domainUpdateStatus = new JSONObject();

      try {
         for (int i = 0; i < domainsList.length(); i++) {
            JSONObject eachDomain = (JSONObject)domainsList.get(i);
            String domainName = eachDomain.optString("DOMAIN_NAME", null);
            if (domainName == null) {
               domainUpdateStatus.put("--", "{\"DOMAIN_STATUS\":\"FAILURE\",\"ERROR_MSG\":\"INVALID_DOMAIN\"}");
            } else {
               Criteria domainCrit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_FLAT_NAME"), domainName, 0);
               domainCrit = domainCrit.or(new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DNS_NAME"), domainName, 0));
               domainCrit = domainCrit.or(new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0));
               DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", domainCrit);
               if (obj.isEmpty()) {
                  domainUpdateStatus.put(domainName, "{\"DOMAIN_STATUS\":\"FAILURE\",\"ERROR_MSG\":\"DOMAIN_NOT_AVAILABLE\"}");
               } else {
                  Row firstMatchedDomain = obj.getFirstRow("ADSMDomainConfiguration");
                  domainName = (String)firstMatchedDomain.get("DOMAIN_NAME");
                  Properties domainDetails = getConfiguredValues(domainName, 1L);
                  String userDistinguishedName = eachDomain.optString("USER_NAME");
                  String userPassword = eachDomain.optString("USER_PASSWORD");
                  String userDomainName = parseUsername(userDistinguishedName);
                  ArrayList dcList = (ArrayList)domainDetails.get("DOMAIN_CONTROLLER_LIST");
                  domainDetails.put("PASSWORD", userPassword);
                  domainDetails.put("USER_NAME", userDomainName);
                  domainDetails.put("USER_DISTINGUISHED_NAME", userDistinguishedName);
                  Boolean isDomainDataFetchable = isDomainDataFetchable(domainName, domainDetails, dcList);
                  if (isDomainDataFetchable) {
                     Row domainRow = obj.getFirstRow("ADSMDomainConfiguration");
                     domainRow.set("USER_NAME", userDomainName);
                     domainRow.set("PASSWORD", userPassword);
                     domainRow.set("USER_DISTINGUISHED_NAME", userDistinguishedName);
                     domainRow.set("IS_AUTHENTICATION_REQUIRED", "true");
                     obj.updateRow(domainRow);
                     CommonUtil.getPersistence(new boolean[0]).update(obj);
                     domainUpdateStatus.put(domainName, "{\"DOMAIN_STATUS\":\"SUCCESS\"}");
                  } else {
                     domainUpdateStatus.put(domainName, "{\"DOMAIN_STATUS\":\"FAILURE\",\"ERROR_MSG\":\"INVALID_OR_INSUFFICIENT_CREDENTIAL\"}");
                  }
               }
            }
         }
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateDomainCredential::" + var18.getMessage(), (Throwable)var18);
      } finally {
         if (domainUpdateStatus.length() > 0) {
            responseObject.put("STATUS", "SUCCESS");
            responseObject.put("DOMAINS", domainUpdateStatus);
         } else {
            responseObject.put("STATUS", "FAILURE");
            responseObject.put("ERROR_MSG", "FAILURE_IN_SERVER");
         }
      }

      return responseObject;
   }

   private static String parseUsername(String userDNName) {
      String userName = null;
      if (userDNName != null) {
         if (userDNName.contains("@")) {
            int pos = userDNName.indexOf(64);
            return userDNName.substring(0, pos);
         }

         if (userDNName.contains("\\")) {
            int pos = userDNName.indexOf(92);
            return userDNName.substring(pos + 1, userDNName.length());
         }
      }

      return userDNName;
   }

   public static int getDomainObjectCount(String domainName, String domainObject) {
      try {
         String tableName = "COMPUTER_OBJECT".equalsIgnoreCase(domainObject)
            ? DomainUtil.getDomainComputerTableName(domainName)
            : DomainUtil.getDomainUserTableName(domainName);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tableName, (Criteria)null);
         return dataObject.size(tableName);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the ::" + var4.getMessage(), (Throwable)var4);
         return 0;
      }
   }

   public static int getDomainUsersCount(String domainName) {
      return getDomainObjectCount(domainName, "USER_OBJECT");
   }

   public static int getDomainComputersCount(String domainName) {
      return getDomainObjectCount(domainName, "COMPUTER_OBJECT");
   }

   public static String getPolicyProp(String domainName, Long loginId, String property) {
      String propVal = "";

      try {
         JSONObject policies = getPolicies(domainName, loginId);
         propVal = policies.optString(property);
         if (property.equals("lockoutDuration") && "".equalsIgnoreCase(propVal)) {
            Properties lockOutpolicies = ADHandler.getAccountLockOutPolicy(domainName, loginId);
            propVal = lockOutpolicies.getProperty(property);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getPolicyProp::" + var6.getMessage(), (Throwable)var6);
      }

      return propVal;
   }

   public static String getMatchingDomainName(String domainName) {
      LOGGER.fine("Entering method: getMatchingDomainName");

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DNS_NAME"), domainName, 0, false);
         criteria = criteria.or(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_FLAT_NAME"), domainName, 0, false);
         criteria = criteria.or(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         DataObject dataObj = DBUtil.getPersistence().get("ADSMDomainConfiguration", criteria);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("ADSMDomainConfiguration");
            domainName = (String)row.get("DOMAIN_NAME");
         }
      } catch (Exception var7) {
         admangLogger.log(Level.WARNING, "Exception in get Domain", (Throwable)var7);
      } finally {
         LOGGER.fine("Exiting method: getMatchingDomainName");
      }

      return domainName;
   }

   public static JSONObject getDomainGeneralDetails(String domainName) {
      JSONObject domainDetails = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMDomainGeneralDetails", "NAME"), domainName, 0, false);
         DataObject dataObj = DBUtil.getPersistence().get("ADSMDomainGeneralDetails", criteria);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("ADSMDomainGeneralDetails");

            for (String col : row.getColumns()) {
               domainDetails.put(col, row.get(col));
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return domainDetails;
   }

   public static void updateDomainUserDetails(String updateData, String loginName, String domainName, String columnName) throws Exception {
      try {
         String tableName = DomainUtil.getDomainUserTableName(domainName);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), loginName, 0);
         DataObject dataObj = DBUtil.getDataObject(tableName, criteria);
         Row row = dataObj.getFirstRow(tableName);
         row.set(columnName, updateData);
         dataObj.updateRow(row);
         CommonUtil.getPersistence(new boolean[0]).update(dataObj);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateDomainUserDetails::" + var8.getMessage(), (Throwable)var8);
      }
   }

   static class GetDomains implements Runnable {
      @Override
      public void run() {
         try {
            ADHandler.getValidDomains();
            Column col = Column.getColumn("ADSMSchedulerStatus", "SCHEDULER_NAME");
            Criteria criteria = new Criteria(col, "DomainDiscovery", 0);
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMSchedulerStatus", criteria);
            Row row = new Row("ADSMSchedulerStatus");
            row.set("SCHEDULER_NAME", "DomainDiscovery");
            row.set("STATUS", "true");
            if (dataObj.isEmpty()) {
               dataObj.addRow(row);
               CommonUtil.getPersistence(new boolean[0]).add(dataObj);
            } else {
               dataObj.updateRow(row);
               CommonUtil.getPersistence(new boolean[0]).update(dataObj);
            }

            if (PersistenceInitializer.isColdStart()) {
               Long time = new Long(System.currentTimeMillis());
               ADSSPPersUtil.updateSyMParameter("INSTALL_TIME", time.toString());
            }
         } catch (Exception var6) {
            DomainHandler.LOGGER.log(Level.SEVERE, ":: Exception in the GetDomains::" + var6.getMessage(), (Throwable)var6);
         }
      }
   }
}
