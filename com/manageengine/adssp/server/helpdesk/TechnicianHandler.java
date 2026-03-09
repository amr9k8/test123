package com.manageengine.adssp.server.helpdesk;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.dbsync.DBSyncLogHandler;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.dbsync.Publisher;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class TechnicianHandler {
   public static final Long SQA_REPORT = new Long(26L);
   public static final Long DISENROLL_USER_ACTION = new Long(40L);
   public static final Long UNBLOCK_USER_ACTION = new Long(168L);
   public static final Long DELETE_USER_ACTION = new Long(41L);
   public static final Long GENERATE_BACKUP_CODE_ACTION = new Long(72L);
   public static final Long DISENROLL_OFFLINE_USER_ACTION = new Long(166L);
   public static final Long ENROLLMENT_ACTION = new Long(70L);
   public static final Long REPORTS_SCHEDULERS_ACION = new Long(103L);
   public static final Long LICENSE_USER_MANAGEMENT_ACTION = new Long(8L);
   public static final Long LICENSE_MANAGEMENT_SCHEDULER_ACTION = new Long(82L);
   public static final Long LICENCE_MANAGEMENT_MENU = new Long(83L);
   public static final Long LOGIN_AGENT_CUSTOMIZE_MANAGE_ACTION = new Long(84L);
   public static final Long CACHED_CREDENTIAL_ACTION = new Long(42L);
   public static final Long REPORTS_MAIL_EXPORT = new Long(86L);
   public static final Long GINA_REPORTS_MAIL_EXPORT = new Long(136L);
   public static final Long RESTRICT_REPORTS_MAIL_EXPORT = new Long(137L);
   public static final Long DISENROLL_FIDO_CREDENTIALS_ACTION = new Long(167L);
   public static final String DIRECTORY_PERMISSIONS = "SSPDirectoryPermissions";
   public static final String USER_PERMISSION_UNIQUE_ID = "USER_PERMISSION_UNIQUE_ID";
   public static final String GROUP_PERMISSION_UNIQUE_ID = "GROUP_PERMISSION_UNIQUE_ID";
   public static final String DIRECTORY_NAME = "DIRECTORY_NAME";
   public static final String IS_WORKGROUP_ENABLED = "IS_WORKGROUP_ENABLED";
   public static final Long DELETE_MFA_TRUST = new Long(170L);
   private static Logger logger = Logger.getLogger(TechnicianHandler.class.getName());
   public static List reportsActionIds = Arrays.asList(
      SQA_REPORT,
      UNBLOCK_USER_ACTION,
      DISENROLL_USER_ACTION,
      DELETE_USER_ACTION,
      GENERATE_BACKUP_CODE_ACTION,
      REPORTS_MAIL_EXPORT,
      REPORTS_SCHEDULERS_ACION,
      DISENROLL_OFFLINE_USER_ACTION,
      DISENROLL_FIDO_CREDENTIALS_ACTION,
      DELETE_MFA_TRUST
   );
   public static List managementActionId = Arrays.asList(
      LICENSE_USER_MANAGEMENT_ACTION, LICENSE_MANAGEMENT_SCHEDULER_ACTION, LOGIN_AGENT_CUSTOMIZE_MANAGE_ACTION, CACHED_CREDENTIAL_ACTION
   );
   public static Long[] extendedActionIDs = new Long[]{
      SQA_REPORT,
      UNBLOCK_USER_ACTION,
      DISENROLL_USER_ACTION,
      DELETE_USER_ACTION,
      GENERATE_BACKUP_CODE_ACTION,
      REPORTS_SCHEDULERS_ACION,
      LICENSE_USER_MANAGEMENT_ACTION,
      LICENSE_MANAGEMENT_SCHEDULER_ACTION,
      LOGIN_AGENT_CUSTOMIZE_MANAGE_ACTION,
      CACHED_CREDENTIAL_ACTION,
      REPORTS_MAIL_EXPORT,
      DISENROLL_OFFLINE_USER_ACTION,
      DISENROLL_FIDO_CREDENTIALS_ACTION,
      DELETE_MFA_TRUST
   };
   public static List selfServiceActionIDs = Arrays.asList(59L, 60L, 61L, 68L, 69L, 71L);
   private static ExecutorService dbSyncThread = null;

   public static Long createUser(String domainName, String loginName, String password, Long roleId, Boolean isWorkgroupEnabled) {
      Long loginId = null;

      try {
         new WritableDataObject();
         Properties properties = new Properties();
         properties.put("name", loginName);
         properties.put("displayName", loginName);
         properties.put("mail", "null");
         properties.put("givenName", "null");
         properties.put("initials", "null");
         properties.put("sn", "null");
         properties.put("PASSWORD", password);
         properties.put("IS_WORKGROUP_ENABLED", isWorkgroupEnabled);
         properties.put("ADMP_ROLE_ID", roleId);
         Long mLiteRoleId = AuthUtil.getRoleId("Administrator");
         loginId = ADSSPUserHandler.addUserDetailsInAAATable(properties, domainName, mLiteRoleId, loginName);
         LicenseUtil.consumeDefaultUserLicenseIfNot(loginId);
         EnrollmentHandler.updateEnrollmentType(loginId, 0L, null, false);
         logger.log(Level.INFO, "Successfully Created Account for HelpDesk user : " + loginName + " of " + domainName + " domain");
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while creating user", (Throwable)var9);
      }

      return loginId;
   }

   public static void resetPassword(Long loginId, String password) throws Exception {
      if (isLoggedOnUser(loginId)) {
         throw new ADSSPException("adssp.configuration.technician.cannot_reset_to_loggedonuser");
      } else {
         try {
            String oldPwd = null;
            String loginName = (String)AuthDBUtil.getObject("AaaLogin", "NAME", "LOGIN_ID", loginId);
            String serviceName = ADSMPersUtil.getServiceName(loginName);
            AuthUtil.changePasswordForUser(loginName, serviceName, oldPwd, password, "ADSelfService Plus Authentication");
         } catch (Exception var6) {
            logger.log(Level.SEVERE, "Exception while resetting password", (Throwable)var6);
         }
      }
   }

   public static boolean isLoggedOnUser(Long loginId) {
      Credential cred = AuthUtil.getUserCredential();
      return cred.getLoginId().equals(loginId);
   }

   public static boolean deleteTechnicianGroup(String groupGUID, String domainName) {
      try {
         Criteria criteria = new Criteria(new Column("ADMPDomainGroupRoleMapping", "OBJECT_GUID"), groupGUID, 0);
         criteria = criteria.and(new Criteria(new Column("ADMPDomainGroupRoleMapping", "DOMAIN_NAME"), domainName, 0));
         DBUtil.getPersistence().delete(criteria);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error in updating user Account", (Throwable)var3);
      }

      return false;
   }

   public static boolean changeRoleID(Long loginID, Long roleID, String credential) {
      return changeRoleID(loginID, roleID, credential, false);
   }

   public static boolean changeRoleID(Long loginID, Long roleID, String credential, boolean isWorkgroupEnabled) {
      try {
         Criteria criteria = new Criteria(new Column("ADMPUsersRoleMapping", "LOGIN_ID"), loginID, 0);
         criteria = criteria.and(new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), ADSSPRoleHandler.getRoleIdForRole("SelfService Portal"), 1));
         DataObject dataObject = DBUtil.getPersistence().get("ADMPUsersRoleMapping", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("ADMPUsersRoleMapping");
            row.set("ADMP_ROLE_ID", roleID);
            row.set("USER_CREDENTIAL", credential);
            dataObject.updateRow(row);
            Long userRoleMappingID = (Long)row.get("UNIQUE_ID");
            DBUtil.getPersistence().update(dataObject);
            if (ADSSPRoleHandler.isLocalUserPermissionEnabled()) {
               criteria = new Criteria(new Column("SSPDirectoryPermissions", "USER_PERMISSION_UNIQUE_ID"), userRoleMappingID, 0);
               dataObject = DBUtil.getPersistence().get("SSPDirectoryPermissions", criteria);
               if (!dataObject.isEmpty() && !isWorkgroupEnabled) {
                  DBUtil.delete(criteria);
               }

               if (dataObject.isEmpty() && isWorkgroupEnabled) {
                  Row rowToBeAdded = new Row("SSPDirectoryPermissions");
                  rowToBeAdded.set("USER_PERMISSION_UNIQUE_ID", userRoleMappingID);
                  rowToBeAdded.set("DIRECTORY_NAME", "localusers.domain");
                  DataObject obj = DBUtil.getPersistence().constructDataObject();
                  obj.addRow(rowToBeAdded);
                  DBUtil.getPersistence().add(obj);
               }
            }

            return true;
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Error in changing user technician role", (Throwable)var10);
      }

      return false;
   }

   public static boolean changeRoleID(String groupGUID, String domainName, Long roleID, Boolean isWorkgroupEnabled) {
      try {
         Criteria criteria = new Criteria(new Column("ADMPDomainGroupRoleMapping", "OBJECT_GUID"), groupGUID, 0);
         criteria = criteria.and(new Criteria(new Column("ADMPDomainGroupRoleMapping", "DOMAIN_NAME"), domainName, 0));
         DataObject dataObject = DBUtil.getPersistence().get("ADMPDomainGroupRoleMapping", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("ADMPDomainGroupRoleMapping");
            row.set("ADMP_ROLE_ID", roleID);
            Long groupMappingID = (Long)row.get("UNIQUE_ID");
            dataObject.updateRow(row);
            DBUtil.getPersistence().update(dataObject);
            criteria = new Criteria(new Column("SSPDirectoryPermissions", "GROUP_PERMISSION_UNIQUE_ID"), groupMappingID, 0);
            dataObject = DBUtil.getPersistence().get("SSPDirectoryPermissions", criteria);
            if (!dataObject.isEmpty() && !isWorkgroupEnabled) {
               DBUtil.delete(criteria);
            }

            if (dataObject.isEmpty() && isWorkgroupEnabled) {
               Row rowToBeAdded = new Row("SSPDirectoryPermissions");
               rowToBeAdded.set("GROUP_PERMISSION_UNIQUE_ID", groupMappingID);
               rowToBeAdded.set("DIRECTORY_NAME", "localusers.domain");
               DataObject obj = DBUtil.getPersistence().constructDataObject();
               obj.addRow(rowToBeAdded);
               DBUtil.getPersistence().add(obj);
            }

            return true;
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Error in changing group technician role", (Throwable)var10);
      }

      return false;
   }

   public static Hashtable getTechnicianUsersMap(Long loginID) {
      Hashtable technicianUserMap = new Hashtable();
      ArrayList<Hashtable> list = new ArrayList<>();
      Connection connection = null;
      DataSet dataSet = null;
      Hashtable domainVsUsers = new Hashtable();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         SelectQuery query = getQueryForTechnicians(loginID, false);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         logger.log(Level.INFO, "The selectQuery is " + relationalAPI.getSelectSQL(query));
         dataSet = relationalAPI.executeQuery(query, connection);
         ArrayList keys = new ArrayList();

         while (dataSet.next()) {
            String key = dataSet.getValue("NAME").toString() + dataSet.getValue("DOMAINNAME").toString();
            if (!keys.contains(key)) {
               keys.add(key);
               String domainName = (String)dataSet.getValue("DOMAINNAME");
               String domainDisplayName = CommonUtil.isADSSPDomain(domainName)
                  ? rb.getString("adssp.common.text.adssp_authentication")
                  : (String)dataSet.getValue("DOMAIN_DISPLAY_NAME");
               String name = (String)dataSet.getValue("NAME");
               Hashtable hashtable = new Hashtable();
               hashtable.put("LOGIN_ID", dataSet.getValue("LOGIN_ID"));
               hashtable.put("ADMP_ROLE_ID", dataSet.getValue("ADMP_ROLE_ID"));
               hashtable.put("NAME", dataSet.getValue("NAME"));
               hashtable.put("ADMP_ROLE_NAME", dataSet.getValue("ADMP_ROLE_NAME"));
               hashtable.put("DOMAINNAME", domainName);
               hashtable.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
               hashtable.put(
                  "IS_WORKGROUP_ENABLED",
                  dataSet.getValue("USER_PERMISSION_UNIQUE_ID") != null && CommonUtil.isLocalUserDomain(dataSet.getAsString("DIRECTORY_NAME"))
               );
               if (LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0) {
                  boolean isActive = dataSet.getValue("SUM") != null
                     && (
                        ((Long)dataSet.getValue("SUM") & LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId())
                              == LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId()
                           || ((Long)dataSet.getValue("SUM") & LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId())
                              == LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId()
                     );
                  hashtable.put("USER_STATUS", isActive || TechnicianUtil.getDefaultAdminLoginId().equals((Long)dataSet.getValue("LOGIN_ID")));
               } else {
                  hashtable.put("USER_STATUS", true);
               }

               if (dataSet.getValue("OBJECT_GUID") != null) {
                  hashtable.put("OBJECT_GUID", dataSet.getValue("OBJECT_GUID"));
               }

               if (!domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
                  if (!domainVsUsers.containsKey(domainName)) {
                     domainVsUsers.put(domainName, new ArrayList());
                  }

                  ArrayList usersList = (ArrayList)domainVsUsers.get(domainName);
                  usersList.add(name);
               }

               hashtable.put("TECHNICIAN_TYPE", "TECHNICIAN_USER");
               list.add(hashtable);
            }
         }
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Error in getting Help desk user details", (Throwable)var22);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      Hashtable domainUserGuidMap = new Hashtable();

      try {
         for (String domainNamex : domainVsUsers.keySet()) {
            String users_Table = DomainUtil.getDomainUserTableName(domainNamex);
            ArrayList users = (ArrayList)domainVsUsers.get(domainNamex);
            Criteria crit = new Criteria(new Column(users_Table, "SAM_ACCOUNT_NAME"), users.toArray(), 8);
            ArrayList userGuidList = new ArrayList();
            DataObject dataObject = DBUtil.getPersistence().get(users_Table, crit);
            if (!dataObject.isEmpty()) {
               Iterator it = dataObject.getRows(users_Table);

               while (it.hasNext()) {
                  Row row = (Row)it.next();
                  userGuidList.add(row.get("OBJECT_GUID"));
               }
            }

            domainUserGuidMap.put(domainNamex, userGuidList);
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Exception while getting domain users GUID map", (Throwable)var21);
      }

      technicianUserMap.put("TECHNICIAN_USER_GUID_MAP", domainUserGuidMap);
      technicianUserMap.put("TECHNICIAN_USER_LIST", list);
      return technicianUserMap;
   }

   public static Hashtable getTechnicianGroupsMap(Long loginID) {
      Hashtable technicianGroupMap = new Hashtable();
      ArrayList<Hashtable> list = new ArrayList<>();
      Connection connection = null;
      DataSet dataSet = null;
      Hashtable domainGroupGuidMap = new Hashtable();

      try {
         SelectQuery selQuery = new SelectQueryImpl(new Table("ADSMGroupGeneralDetails"));
         Join join = new Join("ADSMGroupGeneralDetails", "ADMPDomainGroupRoleMapping", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         selQuery.addJoin(join);
         Join joinDomainName = new Join("ADMPDomainGroupRoleMapping", "ADSMDomainConfiguration", new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 1);
         selQuery.addJoin(joinDomainName);
         Join join5 = new Join("ADMPDomainGroupRoleMapping", "ADMPRoles", new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         selQuery.addJoin(join5);
         Join join6 = new Join(
            "ADMPDomainGroupRoleMapping", "SSPDirectoryPermissions", new String[]{"UNIQUE_ID"}, new String[]{"GROUP_PERMISSION_UNIQUE_ID"}, 1
         );
         selQuery.addJoin(join6);
         if (!ADSSPRoleHandler.isADSSPUser(loginID)) {
            logger.log(Level.INFO, "This is domain user...");
            Properties logonUserProps = ADAuthHandler.getLoginUserDetails(loginID);
            String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
            logger.log(Level.INFO, "prop ::::: " + logonUserProps);
            Criteria criteria = new Criteria(new Column("ADMPDomainGroupRoleMapping", "DOMAIN_NAME"), domainName, 0);
            selQuery.setCriteria(criteria);
         }

         selQuery.addSelectColumn(Column.getColumn("ADMPDomainGroupRoleMapping", "ADMP_ROLE_ID"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DISPLAY_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMGroupGeneralDetails", "GROUP_NAME"));
         selQuery.addSelectColumn(Column.getColumn("ADSMGroupGeneralDetails", "OBJECT_GUID"));
         selQuery.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"));
         selQuery.addSelectColumn(Column.getColumn("SSPDirectoryPermissions", "GROUP_PERMISSION_UNIQUE_ID"));
         selQuery.addSelectColumn(Column.getColumn("SSPDirectoryPermissions", "DIRECTORY_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         logger.log(Level.INFO, "The selectQuery is " + relationalAPI.getSelectSQL(selQuery));
         dataSet = relationalAPI.executeQuery(selQuery, connection);
         ArrayList keys = new ArrayList();

         while (dataSet.next()) {
            String key = dataSet.getValue("GROUP_NAME").toString() + dataSet.getValue("DOMAIN_NAME").toString();
            if (!keys.contains(key)) {
               keys.add(key);
               String domainName = (String)dataSet.getValue("DOMAIN_NAME");
               String domainDisplayName = domainName.equalsIgnoreCase("ADSelfService Plus Authentication")
                  ? I18N.getInstance().getBundle().getString("adssp.common.text.adssp_authentication")
                  : (String)dataSet.getValue("DOMAIN_DISPLAY_NAME");
               Hashtable hashtable = new Hashtable();
               hashtable.put("ADMP_ROLE_ID", dataSet.getValue("ADMP_ROLE_ID"));
               hashtable.put("NAME", dataSet.getValue("GROUP_NAME"));
               hashtable.put("ADMP_ROLE_NAME", dataSet.getValue("ADMP_ROLE_NAME"));
               hashtable.put("DOMAINNAME", domainName);
               hashtable.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
               hashtable.put("OBJECT_GUID", dataSet.getValue("OBJECT_GUID"));
               hashtable.put("TECHNICIAN_TYPE", "TECHNICIAN_GROUP");
               hashtable.put(
                  "IS_WORKGROUP_ENABLED",
                  dataSet.getValue("GROUP_PERMISSION_UNIQUE_ID") != null && CommonUtil.isLocalUserDomain(dataSet.getAsString("DIRECTORY_NAME"))
               );
               hashtable.put("USER_STATUS", true);
               list.add(hashtable);
               if (!domainGroupGuidMap.containsKey(domainName)) {
                  domainGroupGuidMap.put(domainName, new ArrayList());
               }

               ArrayList groupGUIDList = (ArrayList)domainGroupGuidMap.get(domainName);
               groupGUIDList.add(dataSet.getValue("OBJECT_GUID"));
            }
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Error in getting technician groups mapping", (Throwable)var21);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      technicianGroupMap.put("TECHNICIAN_GROUP_GUID_MAP", domainGroupGuidMap);
      technicianGroupMap.put("TECHNICIAN_GROUP_LIST", list);
      return technicianGroupMap;
   }

   public static Hashtable getTechnicianUsersGroups(Long loginId) {
      Hashtable technicianDetails = new Hashtable();
      new ArrayList();
      Hashtable userTechnicianDetail = getTechnicianUsersMap(loginId);
      Hashtable groupTechnicianDetail = getTechnicianGroupsMap(loginId);
      technicianDetails.put("TECHNICIAN_USER_LIST", userTechnicianDetail.get("TECHNICIAN_USER_LIST"));
      technicianDetails.put("TECHNICIAN_USER_GUID_MAP", userTechnicianDetail.get("TECHNICIAN_USER_GUID_MAP"));
      technicianDetails.put("TECHNICIAN_GROUP_LIST", groupTechnicianDetail.get("TECHNICIAN_GROUP_LIST"));
      technicianDetails.put("TECHNICIAN_GROUP_GUID_MAP", groupTechnicianDetail.get("TECHNICIAN_GROUP_GUID_MAP"));
      return technicianDetails;
   }

   public static String getRoleName(String loginName, String domainName) {
      Connection connection = null;
      DataSet dataSet = null;
      String roleName = null;

      try {
         Table baseTable = new Table("AaaLogin");
         Table joinTable = new Table("ADMPUsersRoleMapping");
         Criteria crit = new Criteria(new Column("AaaLogin", "NAME"), loginName, 0);
         crit = crit.and(new Criteria(new Column("AaaLogin", "DOMAINNAME"), domainName, 0));
         Join j = new Join(baseTable, joinTable, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         Join rolesJoin = new Join(joinTable, new Table("ADMPRoles"), new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         SelectQueryImpl sq = new SelectQueryImpl(new Table("AaaLogin"));
         sq.addSelectColumn(new Column("ADMPRoles", "ADMP_ROLE_NAME"));
         sq.addJoin(j);
         sq.addJoin(rolesJoin);
         sq.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            if (roleName == null) {
               roleName = (String)dataSet.getValue("ADMP_ROLE_NAME");
            } else {
               roleName = roleName + "," + (String)dataSet.getValue("ADMP_ROLE_NAME");
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception while getting role name", (Throwable)var15);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return roleName;
   }

   public static SelectQuery getQueryForTechnicians(Long loginID, boolean excludeAdminUser) {
      SelectQuery query = null;

      try {
         Table baseTable = new Table("AaaLogin");
         Table admpUserRole = new Table("ADMPUsersRoleMapping");
         Table admpRoles = new Table("ADMPRoles");
         Table userGeneralDetails = new Table("ADSMUserGeneralDetails");
         Table directoryPermissionTable = new Table("SSPDirectoryPermissions");
         query = new SelectQueryImpl(baseTable);
         query.addSelectColumn(Column.getColumn("AaaLogin", "USER_ID"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "DOMAINNAME"));
         query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"));
         query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"));
         query.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DISPLAY_NAME"));
         query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"));
         query.addSelectColumn(Column.getColumn("SSPDirectoryPermissions", "USER_PERMISSION_UNIQUE_ID"));
         query.addSelectColumn(Column.getColumn("SSPDirectoryPermissions", "DIRECTORY_NAME"));
         Join join1 = new Join(baseTable, admpUserRole, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         Join join2 = new Join(admpUserRole, admpRoles, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         Join join3 = new Join(baseTable, userGeneralDetails, new String[]{"NAME", "DOMAINNAME"}, new String[]{"SAM_ACCOUNT_NAME", "DOMAIN_NAME"}, 1);
         Join join5 = new Join(admpUserRole, directoryPermissionTable, new String[]{"UNIQUE_ID"}, new String[]{"USER_PERMISSION_UNIQUE_ID"}, 1);
         query.addJoin(join1);
         query.addJoin(join2);
         query.addJoin(join3);
         query.addJoin(join5);
         Join joinDomainName = new Join(baseTable, Table.getTable("ADSMDomainConfiguration"), new String[]{"DOMAINNAME"}, new String[]{"DOMAIN_NAME"}, 1);
         query.addJoin(joinDomainName);
         if (LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0) {
            SelectQuery licenseSql = new SelectQueryImpl(Table.getTable("SSPLicenseComponentVsUserEntity"));
            Column column = new Column("SSPLicenseComponentVsUserEntity", "COMPONENT_ID", "SUM").summation();
            column.setColumnAlias("SUM");
            licenseSql.addSelectColumn(column);
            licenseSql.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", "USER_ID"));
            licenseSql.addGroupByColumn(new Column("SSPLicenseComponentVsUserEntity", "USER_ID"));
            licenseSql.setCriteria(new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "STATUS"), true, 0));
            DerivedTable licenseTable = new DerivedTable("SSPLicenseComponentVsUserEntity", licenseSql);
            Join join4 = new Join(Table.getTable("AaaLogin"), licenseTable, new String[]{"LOGIN_ID"}, new String[]{"USER_ID"}, 1);
            query.addJoin(join4);
            query.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", "SUM"));
         }

         Criteria criteria = new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000L, 1);
         if (excludeAdminUser) {
            criteria = criteria.and(new Criteria(new Column("AaaLogin", "LOGIN_ID"), 1L, 1));
         } else if (!ADSSPRoleHandler.isADSSPUser(loginID)) {
            logger.log(Level.INFO, "This is domain user...");
            Properties logonUserProps = ADAuthHandler.getLoginUserDetails(loginID);
            String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
            logger.log(Level.INFO, "prop ::::: " + logonUserProps);
            criteria = criteria.and(new Criteria(new Column("AaaLogin", "DOMAINNAME"), domainName, 0));
         }

         query.setCriteria(criteria);
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception while getting query for technicians", (Throwable)var17);
      }

      return query;
   }

   public static JSONArray getExtendedActions() {
      JSONArray extendedActions = new JSONArray();

      try {
         String baseTable = "ADSSPOperations";
         SelectQuery query = new SelectQueryImpl(new Table(baseTable));
         query.addSelectColumn(Column.getColumn(baseTable, "*"));
         query.addSelectColumn(Column.getColumn("ADSSPRolePermissions", "*"));
         query.addJoin(new Join(baseTable, "ADSSPRolePermissions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 1));
         query.setCriteria(new Criteria(Column.getColumn("ADSSPOperations", "ACTION_ID"), extendedActionIDs, 8));
         DataObject operVsPermsDO = DBUtil.getPersistence().get(query);
         DataObject roleDO = DBUtil.getPersistence().get("ADMPRoles", new Criteria(Column.getColumn("ADMPRoles", "ADMP_ROLE_ID"), 10000, 1));
         Iterator roleIt = roleDO.getRows("ADMPRoles");

         while (roleIt.hasNext()) {
            List<Object> reportsList = new ArrayList<>();
            List<Object> managementList = new ArrayList<>();
            Row roleRow = (Row)roleIt.next();
            Long roleID = (Long)roleRow.get("ADMP_ROLE_ID");
            JSONObject roleObj = new JSONObject();
            roleObj.put("ID", roleID);
            roleObj.put("NAME", (String)roleRow.get("ADMP_ROLE_NAME"));
            JSONArray actions = new JSONArray();

            for (Long actionID : extendedActionIDs) {
               JSONObject actionObj = new JSONObject();
               actionObj.put("ID", actionID);
               Row actionRow = operVsPermsDO.getRow("ADSSPOperations", new Criteria(Column.getColumn("ADSSPOperations", "ACTION_ID"), actionID, 0));
               String name = (String)actionRow.get("ACTION_NAME");
               if (actionID == SQA_REPORT) {
                  name = "adssp.config.admin_tool.technician.permission.view_sqa_report";
               } else if (actionID == GENERATE_BACKUP_CODE_ACTION) {
                  name = "adssp.config.admin_tool.technician.permission.backup_code";
               }

               actionObj.put("NAME", name);
               boolean enabled = false;
               Criteria permissionCrit = new Criteria(Column.getColumn("ADSSPRolePermissions", "ADMP_ROLE_ID"), roleID, 0);
               permissionCrit = permissionCrit.and(new Criteria(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"), actionID, 0));
               if (operVsPermsDO.getRow("ADSSPRolePermissions", permissionCrit) != null) {
                  enabled = true;
               }

               actionObj.put("ENABLED", enabled);
               actionObj.put("IS_DISABLED", false);
               if (reportsActionIds.contains(actionID)) {
                  reportsList.add(actionObj);
               } else if (managementActionId.contains(actionID)) {
                  managementList.add(actionObj);
               }

               actions.put(actionObj);
            }

            JSONObject action = new JSONObject();
            action.put("adssp.help_desk.technician.rolesettings.reports", reportsList);
            action.put("adssp.help_desk.technician.rolesettings.management", managementList);
            roleObj.put("ACTIONS", action);
            extendedActions.put(roleObj);
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Exception while getting extended actions", (Throwable)var21);
      }

      return extendedActions;
   }

   public static boolean changeRolePermission(Long roleID, JSONArray actions, String moduleKey) {
      boolean success = false;

      try {
         DataObject rolePermissionDO = DBUtil.getDataObject("ADSSPRolePermissions", (Criteria)null);

         for (int i = 0; i < actions.length(); i++) {
            JSONObject json = actions.getJSONObject(i);
            Boolean isEnabled = json.optBoolean("ENABLED");
            Long actionID = json.getLong("ID");
            if (isValidAction(moduleKey, actionID)) {
               if (!isEnabled) {
                  removeRolePermission(rolePermissionDO, roleID, actionID);
               } else {
                  addRolePermission(rolePermissionDO, roleID, actionID);
               }

               delegateChildActions(actionID, rolePermissionDO, roleID, isEnabled);
               delegateParentActions(actionID, rolePermissionDO, roleID, isEnabled);
               success = true;
            }

            DBUtil.getPersistence().update(rolePermissionDO);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in changeRolePermission" + var9.getMessage(), (Throwable)var9);
         success = false;
      }

      return success;
   }

   public static JSONObject getActionObject(JSONArray actions, Long actionId) {
      for (int i = 0; i < actions.length(); i++) {
         JSONObject json = actions.getJSONObject(i);
         if (actionId.equals(json.getLong("ID"))) {
            return json;
         }
      }

      return null;
   }

   public static void changeTechnicianSchedulerProps(Long loginId) {
      SchedulerHandler.changeTechnicianSchedulerProps(loginId);
   }

   public static void removeTechnicianRole(Long loginId) {
      try {
         Criteria removeCrit = new Criteria(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
         removeCrit = removeCrit.and(
            new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), ADSSPRoleHandler.getRoleIdForRole("SelfService Portal"), 1)
         );
         DBUtil.delete(removeCrit, PersistenceFactory.SSPPersistenceBean.Default);
         Criteria selectCriteria = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", selectCriteria);
         Row row = dataObject.getRow("AaaLogin");
         String domainName = (String)row.get("DOMAINNAME");
         Publisher publisher = DBSyncModulesContainer.getPublisher();
         publisher.createRow("TechnicianSync", 3);
         publisher.addColumn("IS_PRODUCT_USER", domainName.equals(com.manageengine.ads.fw.util.CommonUtil.getApplicationDomainName()) ? "true" : "false", null);
         publisher.addColumn("NAME", (String)row.get("NAME"), null);
         publisher.addColumn("DOMAINNAME", domainName, null);
         publisher.addRowtoEvent();
         JSONObject event = publisher.getEventToPublish();
         DBSyncLogHandler.addEvent(event);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception while removing technician role", (Throwable)var8);
      }
   }

   public static void createADSSPTechnician(String loginName, String password, Long roleId) throws Exception {
      createADSSPTechnician(loginName, password, roleId, false);
   }

   public static void createADSSPTechnician(String loginName, String password, Long roleId, Boolean isWorkgroupEnabled) throws Exception {
      String domainName = "ADSelfService Plus Authentication";
      String roleName = getRoleName(loginName, domainName);
      if (roleName == null) {
         if (LicenseUtil.isUserCountExceeded()) {
            throw new Exception("adssp.configuration.technician.user_count_exceeded");
         } else {
            Long loginId = createUser(domainName, loginName, password, roleId, isWorkgroupEnabled);
            logger.log(Level.INFO, "Successfully changed role of user : " + loginName + " of " + domainName + " domain to technician.LoginId :: " + loginId);
         }
      } else {
         throw new Exception("adssp.configuration.technician.user_account_exist");
      }
   }

   private static void addDomainUserTechnician(String domainName, JSONArray loginNameArr, Long roleId, Boolean isWorkgroupEnabled) throws Exception {
      try {
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();

         for (int i = 0; i < loginNameArr.length(); i++) {
            String userDN = loginNameArr.getString(i);
            Properties properties = ADSSPUserHandler.getUserDetails(userDN, domainName);
            String loginName = properties.getProperty("sAMAccountName");
            String roleName = getRoleName(loginName, domainName);
            if (roleName == null) {
               if (LicenseUtil.isUserCountExceeded()) {
                  throw new Exception("adssp.configuration.technician.user_count_exceeded");
               }

               Long loginId = ADSSPUserHandler.addDomainUserTechnician(properties, domainName, true, roleId, new String(), isWorkgroupEnabled);
               logger.log(Level.INFO, "Successfully Created Account for HelpDesk user : " + loginName + " of " + domainName + " domain. LoginId = " + loginId);
            } else {
               if (!roleName.equals("SelfService Portal")) {
                  throw new Exception("adssp.configuration.technician.user_account_exist");
               }

               Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
               LicenseUtil.consumeDefaultUserLicenseIfNot(loginId);
               if (loginId != null) {
                  Row userRole = new Row("ADMPUsersRoleMapping");
                  userRole.set("ADMP_ROLE_ID", roleId);
                  userRole.set("LOGIN_ID", loginId);
                  userRole.set("USER_CREDENTIAL", new String());
                  dataObject.addRow(userRole);
                  if (!ADSSPRoleHandler.DOMAIN_USER_ROLE_ID.equals(roleId) && isWorkgroupEnabled) {
                     Row directoryPermissionsRow = new Row("SSPDirectoryPermissions");
                     directoryPermissionsRow.set("USER_PERMISSION_UNIQUE_ID", userRole.get("UNIQUE_ID"));
                     directoryPermissionsRow.set("DIRECTORY_NAME", "localusers.domain");
                     dataObject.addRow(directoryPermissionsRow);
                  }

                  logger.log(Level.INFO, "Successfully added role of user : " + loginName + " of " + domainName + " domain to technician.");
               }
            }
         }

         DBUtil.getPersistence().add(dataObject);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception while adding domain user technician", (Throwable)var13);
         throw var13;
      }
   }

   private static void addDomainGroupTechnician(String domainName, JSONArray groupGUIDArr, Long roleId, Boolean isWorkgroupEnabled) {
      try {
         DataObject obj = DBUtil.getPersistence().constructDataObject();

         for (int i = 0; i < groupGUIDArr.length(); i++) {
            Row groupTechRow = new Row("ADMPDomainGroupRoleMapping");
            groupTechRow.set("DOMAIN_NAME", domainName);
            groupTechRow.set("ADMP_ROLE_ID", roleId);
            groupTechRow.set("OBJECT_GUID", groupGUIDArr.getString(i));
            obj.addRow(groupTechRow);
            if (isWorkgroupEnabled) {
               Row directoryPermissionsRow = new Row("SSPDirectoryPermissions");
               directoryPermissionsRow.set("GROUP_PERMISSION_UNIQUE_ID", groupTechRow.get("UNIQUE_ID"));
               directoryPermissionsRow.set("DIRECTORY_NAME", "localusers.domain");
               obj.addRow(directoryPermissionsRow);
            }
         }

         DBUtil.getPersistence().update(obj);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception while adding domain group technician", (Throwable)var8);
      }
   }

   public static void addDomainTechnician(String domainName, JSONArray loginNameArr, JSONArray groupGUIDArr, Long roleId) throws Exception {
      addDomainTechnician(domainName, loginNameArr, groupGUIDArr, roleId, false);
   }

   public static void addDomainTechnician(String domainName, JSONArray loginNameArr, JSONArray groupGUIDArr, Long roleId, Boolean isWorkgroupEnabled) throws Exception {
      try {
         if (loginNameArr.length() > 0) {
            addDomainUserTechnician(domainName, loginNameArr, roleId, isWorkgroupEnabled);
         }

         if (groupGUIDArr.length() > 0) {
            addDomainGroupTechnician(domainName, groupGUIDArr, roleId, isWorkgroupEnabled);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while adding domain technician", (Throwable)var6);
         throw var6;
      }
   }

   public static void removeRolePermission(DataObject dobj, Long roleID, Long actionID) throws Exception {
      Criteria permissionCrit = new Criteria(Column.getColumn("ADSSPRolePermissions", "ADMP_ROLE_ID"), roleID, 0);
      permissionCrit = permissionCrit.and(new Criteria(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"), actionID, 0));
      Iterator rows = dobj.getRows("ADSSPRolePermissions", permissionCrit);
      if (rows.hasNext()) {
         dobj.deleteRows("ADSSPRolePermissions", permissionCrit);
      }
   }

   public static void addRolePermission(DataObject dobj, Long roleID, Long actionID) throws Exception {
      Criteria permissionCrit = new Criteria(Column.getColumn("ADSSPRolePermissions", "ADMP_ROLE_ID"), roleID, 0);
      permissionCrit = permissionCrit.and(new Criteria(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"), actionID, 0));
      Iterator rows = dobj.getRows("ADSSPRolePermissions", permissionCrit);
      if (!rows.hasNext()) {
         Row permissionRow = new Row("ADSSPRolePermissions");
         permissionRow.set("ADMP_ROLE_ID", roleID);
         permissionRow.set("ACTION_ID", actionID);
         dobj.addRow(permissionRow);
      }
   }

   public static void delegateChildActions(Long actionId, DataObject rolePermissionDO, Long roleID, boolean isEnabled) throws Exception {
      JSONArray childActions = ActionHandler.getInstance().getChildAction(actionId, new String[]{"ACTION_ID"});

      for (int childIndex = 0; childActions != null && childIndex < childActions.length(); childIndex++) {
         JSONObject childActionObj = childActions.optJSONObject(childIndex);
         Long childActionId = childActionObj.optLong("ACTION_ID");
         if (!isEnabled) {
            removeRolePermission(rolePermissionDO, roleID, childActionId);
         } else {
            addRolePermission(rolePermissionDO, roleID, childActionId);
         }

         delegateChildActions(childActionId, rolePermissionDO, roleID, isEnabled);
      }
   }

   public static void delegateParentActions(Long actionId, DataObject rolePermissionDO, Long roleID, boolean isEnabled) throws Exception {
      JSONArray parentActions = ActionHandler.getInstance().getParentAction(actionId, new String[]{"PARENT_ACTION_ID"});

      for (int parentIndex = 0; parentActions != null && parentIndex < parentActions.length(); parentIndex++) {
         JSONObject parentActionObject = parentActions.optJSONObject(parentIndex);
         Long parentActionId = parentActionObject.optLong("PARENT_ACTION_ID");
         if (!isEnabled) {
            boolean isChildPresent = isParentActionsChildrenPresent(parentActionId, rolePermissionDO, roleID);
            if (!isChildPresent) {
               removeRolePermission(rolePermissionDO, roleID, parentActionId);
            }
         } else {
            addRolePermission(rolePermissionDO, roleID, parentActionId);
         }

         delegateParentActions(parentActionId, rolePermissionDO, roleID, isEnabled);
      }
   }

   public static boolean isParentActionsChildrenPresent(Long parentActionID, DataObject rolePermissionDO, Long roleId) throws Exception {
      JSONArray childActions = ActionHandler.getInstance().getChildAction(parentActionID, new String[]{"ACTION_ID"});

      for (int childIndex = 0; childActions != null && childIndex < childActions.length(); childIndex++) {
         JSONObject childActionObj = childActions.optJSONObject(childIndex);
         Long childActionId = childActionObj.optLong("ACTION_ID");
         Criteria permissionCrit = new Criteria(Column.getColumn("ADSSPRolePermissions", "ADMP_ROLE_ID"), roleId, 0);
         permissionCrit = permissionCrit.and(new Criteria(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"), childActionId, 0));
         Iterator rows = rolePermissionDO.getRows("ADSSPRolePermissions", permissionCrit);
         if (rows.hasNext()) {
            return true;
         }
      }

      return false;
   }

   public static List getChildActionNames(HttpServletRequest request, String actionName) throws Exception {
      JSONObject actionObject = ActionHandler.getInstance().getActionNameDetails(actionName, "ACTION_NAME", new String[]{"ACTION_ID"});
      Long actionId = actionObject.optLong("ACTION_ID");
      List childActionNamesForUser = new ArrayList();
      JSONArray childActions = ActionHandler.getInstance().getChildAction(actionId, new String[]{"ACTION_ID", "ACTION_NAME"});

      for (int i = 0; i < childActions.length(); i++) {
         JSONObject childActionObject = childActions.optJSONObject(i);
         Long childActionId = childActionObject.optLong("ACTION_ID");
         String childActionName = childActionObject.optString("ACTION_NAME");
         if (ADSSPRoleHandler.isActionIdPresentForUser(request, childActionId)) {
            childActionNamesForUser.add(childActionName);
         }
      }

      return childActionNamesForUser;
   }

   public static boolean isValidAction(String moduleKey, Long actionId) {
      boolean isValidAction = false;
      if (!Arrays.asList(extendedActionIDs).contains(actionId)) {
         return isValidAction;
      } else {
         if (moduleKey.equals("adssp.help_desk.technician.rolesettings.management") && managementActionId.contains(actionId)) {
            isValidAction = true;
         } else if (moduleKey.equals("adssp.help_desk.technician.rolesettings.reports") && reportsActionIds.contains(actionId)) {
            isValidAction = true;
         }

         return isValidAction;
      }
   }

   public static void syncTechnicianDetails() {
      if (dbSyncThread == null) {
         dbSyncThread = Executors.newFixedThreadPool(1);
      }

      dbSyncThread.execute(new Runnable() {
         @Override
         public void run() {
            try {
               DBSynchronizer.syncWithSubscribers();
            } catch (Exception var2) {
               TechnicianHandler.logger.log(Level.INFO, "Exception during technician sync: " + var2);
            }
         }
      });
   }

   public static int getTechnicianCount() {
      int count = 0;

      try {
         Table baseTable = new Table("AaaLogin");
         Table joinTable = new Table("ADMPUsersRoleMapping");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1);
         query.addJoin(join);
         Criteria criteria = new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000, 1);
         criteria = criteria.and(new Criteria(new Column("AaaLogin", "LOGIN_ID"), 1, 1));
         Column countColumn = new Column(null, "*");
         query.addSelectColumn(countColumn.count());
         query.setCriteria(criteria);
         count = DBUtil.getCount(query);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in the getTechnicianCount" + var7.getMessage(), (Throwable)var7);
      }

      return count;
   }
}
