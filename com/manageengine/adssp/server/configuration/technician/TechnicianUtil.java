package com.manageengine.adssp.server.configuration.technician;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.GroupUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class TechnicianUtil {
   private static final Logger LOGGER = Logger.getLogger(TechnicianUtil.class.getName());

   public static ArrayList getRolesForId(Long loginId) {
      LOGGER.fine("Entering method: getRolesForId");
      ArrayList roleList = new ArrayList();

      try {
         if (loginId != 0L && loginId != null) {
            JSONObject userProps = new JSONObject();
            userProps = UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"NAME", "DOMAINNAME"}, userProps);
            String loginName = (String)userProps.get("NAME");
            String domainName = (String)userProps.get("DOMAINNAME");
            roleList = getRolesForId(loginName, domainName);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getRolesForId", (Throwable)var8);
      } finally {
         LOGGER.fine("Exiting method: getRolesForId");
      }

      return roleList;
   }

   public static ArrayList getRolesForId(String loginName, String domainName) {
      LOGGER.fine("Entering method: getRolesForId(loginName, domainName)");
      ArrayList roleList = new ArrayList();

      try {
         roleList = getRolesForUser(loginName, domainName);
         if (hasDomainGroupRole(domainName) && (roleList.size() == 0 || roleList.contains("SelfService Portal"))) {
            ArrayList userGroups = GroupUtil.getGroupMemebers(loginName, domainName);
            ArrayList groupsGUID = GroupUtil.getGroupsGUIDListFromDN(userGroups, domainName);
            ArrayList groupRoleList = getRolesForGroups(domainName, groupsGUID);
            if (groupRoleList.size() > 0) {
               roleList.addAll(groupRoleList);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in getRolesForId", (Throwable)var9);
      } finally {
         LOGGER.fine("Exiting method: getRolesForId(loginName, domainName)");
      }

      return roleList;
   }

   public static ArrayList getRolesForUser(String samAccName, String domainName) {
      LOGGER.fine("Entering method: getRolesForUser");
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Table baseTable = Table.getTable("ADMPUsersRoleMapping");
         Table joinTable = Table.getTable("ADMPRoles");
         Table directoryPermissionTable = new Table("SSPDirectoryPermissions");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         query.addJoin(join);
         Join j = new Join(baseTable, Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         query.addJoin(j);
         Join userPermissionJoin = new Join(baseTable, directoryPermissionTable, new String[]{"UNIQUE_ID"}, new String[]{"USER_PERMISSION_UNIQUE_ID"}, 1);
         query.addJoin(userPermissionJoin);
         query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_ID"));
         query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "*"));
         query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"));
         query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"));
         query.addSelectColumn(Column.getColumn("SSPDirectoryPermissions", "USER_PERMISSION_UNIQUE_ID"));
         query.addSelectColumn(Column.getColumn("SSPDirectoryPermissions", "DIRECTORY_NAME"));
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), samAccName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         query.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            String roleName = dataSet.getAsString("ADMP_ROLE_NAME");
            list.add(roleName);
            String directoryName = dataSet.getAsString("DIRECTORY_NAME");
            if (!list.contains(directoryName) && !"SelfService Portal".equalsIgnoreCase(roleName) && dataSet.getValue("USER_PERMISSION_UNIQUE_ID") != null) {
               list.add(directoryName);
            }
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception in getRolesForUser", (Throwable)var19);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
         LOGGER.fine("Exiting method: getRolesForUser");
      }

      return list;
   }

   public static ArrayList getRolesForGroups(String domainName, ArrayList groupsGUID) {
      LOGGER.fine("Entering method: getRolesForGroups");
      ArrayList list = new ArrayList();
      if (groupsGUID != null && groupsGUID.size() != 0) {
         Hashtable roleIdNameMap = getRoleIdNameMap();
         Connection connection = null;
         DataSet dataSet = null;

         try {
            Table domainGroupMappingTable = Table.getTable("ADMPDomainGroupRoleMapping");
            Table directoryPermissionTable = new Table("SSPDirectoryPermissions");
            SelectQuery query = new SelectQueryImpl(domainGroupMappingTable);
            Join groupPermissionJoin = new Join(
               domainGroupMappingTable, directoryPermissionTable, new String[]{"UNIQUE_ID"}, new String[]{"GROUP_PERMISSION_UNIQUE_ID"}, 1
            );
            query.addJoin(groupPermissionJoin);
            query.addSelectColumn(Column.getColumn("ADMPDomainGroupRoleMapping", "ADMP_ROLE_ID"));
            query.addSelectColumn(Column.getColumn("SSPDirectoryPermissions", "GROUP_PERMISSION_UNIQUE_ID"));
            query.addSelectColumn(Column.getColumn("SSPDirectoryPermissions", "DIRECTORY_NAME"));
            Criteria crit = new Criteria(
               Column.getColumn("ADMPDomainGroupRoleMapping", "OBJECT_GUID"), groupsGUID.toArray(new String[groupsGUID.size()]), 8, false
            );
            crit = crit.and(new Criteria(Column.getColumn("ADMPDomainGroupRoleMapping", "DOMAIN_NAME"), domainName, 0, false));
            query.setCriteria(crit);
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(query, connection);

            while (dataSet.next()) {
               Long roleId = dataSet.getAsLong("ADMP_ROLE_ID");
               String roleName = (String)roleIdNameMap.get(roleId);
               if (!list.contains(roleName)) {
                  list.add(roleName);
               }

               String directoryName = dataSet.getAsString("DIRECTORY_NAME");
               if (!list.contains(directoryName) && !"SelfService Portal".equalsIgnoreCase(roleName) && dataSet.getValue("GROUP_PERMISSION_UNIQUE_ID") != null) {
                  list.add(directoryName);
               }
            }
         } catch (Exception var18) {
            LOGGER.log(Level.SEVERE, "Exception in getRolesForGroups", (Throwable)var18);
         } finally {
            DBUtil.closeQuietly(connection, dataSet);
         }
      }

      if (list.contains("Operator") && list.contains("Super Admin")) {
         list.remove("Operator");
      }

      LOGGER.fine("Exiting method: getRolesForGroups");
      return list;
   }

   public static boolean hasDomainGroupRole(String domainName) {
      LOGGER.fine("Entering method: hasDomainGroupRole");

      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPDomainGroupRoleMapping", "DOMAIN_NAME"), domainName, 0, false);
         DataObject obj = CommonUtil.getPersistence().get("ADMPDomainGroupRoleMapping", crit);
         return !obj.isEmpty();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in hasDomainGroupRole ", (Throwable)var7);
      } finally {
         LOGGER.fine("Exiting method: hasDomainGroupRole");
      }

      return false;
   }

   public static ArrayList getRolesForDomainUser(String samAccName, String domainName, ArrayList groupsGUID) {
      ArrayList roleList = getRolesForUser(samAccName, domainName);
      if (groupsGUID != null && groupsGUID.size() != 0 && (roleList.size() == 0 || roleList.contains("SelfService Portal") && roleList.size() == 1)) {
         ArrayList groupRoleList = getRolesForGroups(domainName, groupsGUID);
         roleList.addAll(groupRoleList);
      }

      return roleList;
   }

   public static ArrayList<Long> getActionIdsOfRoles(Long loginID) {
      LOGGER.fine("Entering method: getActionIdsOfRoles");
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList<Long> list = new ArrayList<>();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADMPUsersRoleMapping"));
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"), loginID, 0);
         query.setCriteria(criteria);
         query.addSelectColumn(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"));
         query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"));
         query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"));
         Join roleJoin = new Join("ADMPUsersRoleMapping", "ADSSPRolePermissions", new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         query.addJoin(roleJoin);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            list.add((Long)dataSet.getValue("ACTION_ID"));
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in getActionIdsOfRoles ", (Throwable)var11);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
         LOGGER.fine("Exiting method: getActionIdsOfRoles");
      }

      return list;
   }

   public static ArrayList<Long> getActionIdsOfRoles(ArrayList adsspRoles) {
      LOGGER.fine("Entering method: getActionIdsOfRoles(ArrayList adsspRoles)");
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList<Long> list = new ArrayList<>();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADMPRoles"));
         Criteria criteria = new Criteria(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"), adsspRoles.toArray(), 8);
         query.setCriteria(criteria);
         query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"));
         query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_ID"));
         query.addSelectColumn(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"));
         Join roleJoin = new Join("ADMPRoles", "ADSSPRolePermissions", new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         query.addJoin(roleJoin);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            list.add((Long)dataSet.getValue("ACTION_ID"));
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in getActionIdsOfRoles ", (Throwable)var11);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
         LOGGER.fine("Exiting method: getActionIdsOfRoles(ArrayList adsspRoles)");
      }

      return list;
   }

   public static Hashtable getRoleIdNameMap() {
      Hashtable roleIdNameMap = new Hashtable();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADMPRoles", (Criteria)null);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADMPRoles");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long roleId = (Long)r.get("ADMP_ROLE_ID");
               String roleName = (String)r.get("ADMP_ROLE_NAME");
               roleIdNameMap.put(roleId, roleName);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getRoleIdNameMap", (Throwable)var6);
      }

      return roleIdNameMap;
   }

   public static Long getDefaultAdminLoginId() {
      return 1L;
   }

   public static String getDefaultAdminName() {
      return "admin";
   }
}
