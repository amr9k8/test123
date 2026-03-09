package com.adventnet.sym.adsm.common.server.util;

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
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import org.json.JSONObject;

public class TechnicianUtil {
   public static ArrayList getRolesForId(Long loginId) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList list = new ArrayList();

      try {
         Table baseTable = Table.getTable("ADMPRoles");
         Table joinTable = Table.getTable("ADMPUsersRoleMapping");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         query.addJoin(join);
         query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"));
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
         query.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            list.add((String)dataSet.getValue("ADMP_ROLE_NAME"));
         }

         if (list.size() == 0 || list.contains("SelfService Portal")) {
            JSONObject userProps = new JSONObject();
            userProps = UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"NAME", "DOMAINNAME"}, userProps);
            String loginName = (String)userProps.get("NAME");
            String domainName = (String)userProps.get("DOMAINNAME");
            List<String> attributes = new ArrayList<>(
               Arrays.asList("samAccountName", "distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID")
            );
            Properties userPro = UserUtil.getUserObjectDetails(loginName, domainName, attributes.toArray(new String[attributes.size()]), true);
            ArrayList userGroups = (ArrayList)userPro.get("memberOf");
            String primaryGroup = GroupUtil.getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
            if (primaryGroup != null) {
               userGroups.add(primaryGroup);
            }

            ArrayList groupGUID = GroupUtil.getGroupsGUIDListFromDN(userGroups, domainName);
            Hashtable roleIdNameMap = getRoleIdNameMap();
            Criteria crit = new Criteria(
               Column.getColumn("ADMPDomainGroupRoleMapping", "OBJECT_GUID"), groupGUID.toArray(new String[groupGUID.size()]), 8, false
            );
            crit = crit.and(new Criteria(Column.getColumn("ADMPDomainGroupRoleMapping", "DOMAIN_NAME"), domainName, 0, false));
            DataObject obj = CommonUtil.getPersistence().get("ADMPDomainGroupRoleMapping", crit);
            if (!obj.isEmpty()) {
               Iterator it = obj.getRows("ADMPDomainGroupRoleMapping");

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  Long roleId = (Long)r.get("ADMP_ROLE_ID");
                  String roleName = (String)roleIdNameMap.get(roleId);
                  if (!list.contains(roleName)) {
                     list.add(roleName);
                  }
               }
            }
         }

         if (list.contains("SelfService Portal") && list.size() > 1) {
            list.remove("SelfService Portal");
         }

         if (list.contains("Operator") && list.size() > 1) {
            list.remove("Operator");
         }
      } catch (Exception var37) {
         var37.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var36) {
               var36.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var35) {
               var35.printStackTrace();
            }
         }
      }

      return list;
   }

   public static Properties getURLVsActionIds() {
      Properties pro = new Properties();

      try {
         DataObject obj = com.manageengine.ads.fw.util.CommonUtil.getCachedPersistence().get("ADSSPOperationURLs", (Criteria)null);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("ADSSPOperationURLs");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               pro.setProperty(r.get("ACTION_URL").toString(), r.get("ACTION_ID").toString());
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return pro;
   }

   public static ArrayList<Long> getRoleMappedActionIDs(Long loginID) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList<Long> list = new ArrayList<>();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADMPUsersRoleMapping"));
         boolean isDefaultAdmin = ADMPRoleHandler.isDefaultAdmin(loginID);
         if (!isDefaultAdmin) {
            Criteria criteria = new Criteria(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"), loginID, 0);
            query.setCriteria(criteria);
            query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"));
            query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"));
            query.addSelectColumn(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"));
            Join roleJoin = new Join("ADMPUsersRoleMapping", "ADSSPRolePermissions", new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
            query.addJoin(roleJoin);
         } else {
            query = new SelectQueryImpl(Table.getTable("ADSSPOperations"));
            query.setCriteria((Criteria)null);
            query.addSelectColumn(Column.getColumn("ADSSPOperations", "ACTION_ID"));
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            list.add((Long)dataSet.getValue("ACTION_ID"));
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var18) {
               var18.printStackTrace();
            }
         }
      }

      return list;
   }

   public static ArrayList<Long> getRoleMappedActionIDs(Long loginID, ArrayList adsspRoles) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList<Long> list = new ArrayList<>();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADMPRoles"));
         boolean isDefaultAdmin = ADMPRoleHandler.isDefaultAdmin(loginID);
         if (isDefaultAdmin) {
            query = new SelectQueryImpl(Table.getTable("ADSSPOperations"));
            query.setCriteria((Criteria)null);
            query.addSelectColumn(Column.getColumn("ADSSPOperations", "ACTION_ID"));
         } else {
            if (adsspRoles != null && adsspRoles.size() != 0) {
               Criteria criteria = new Criteria(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"), adsspRoles.toArray(), 8);
               query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"));
               query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_ID"));
               query.setCriteria(criteria);
            } else {
               Criteria criteria = new Criteria(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"), loginID, 0);
               query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"));
               query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"));
               query.setCriteria(criteria);
            }

            query.addSelectColumn(Column.getColumn("ADSSPRolePermissions", "ACTION_ID"));
            Join roleJoin = new Join("ADMPRoles", "ADSSPRolePermissions", new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
            query.addJoin(roleJoin);
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            list.add((Long)dataSet.getValue("ACTION_ID"));
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var18) {
               var18.printStackTrace();
            }
         }
      }

      return list;
   }

   public static ArrayList<String> getTechnicians(String domainName) {
      ArrayList techList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Table aaaLogin = Table.getTable("AaaLogin");
         Table userRoleMapping = Table.getTable("ADMPUsersRoleMapping");
         SelectQuery query = new SelectQueryImpl(aaaLogin);
         Criteria domainCrit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
         Join usersRole = new Join(aaaLogin, userRoleMapping, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1);
         Join roleName = new Join(userRoleMapping, Table.getTable("ADMPRoles"), new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 1);
         domainCrit.and(new Criteria(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"), "SelfService Portal", 1));
         domainCrit.and(new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), "1", 1));
         query.addJoin(usersRole);
         query.addJoin(roleName);
         query.setCriteria(domainCrit);
         query.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            techList.add((String)dataSet.getValue("NAME"));
         }
      } catch (Exception var23) {
         var23.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var22) {
               var22.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var21) {
               var21.printStackTrace();
            }
         }
      }

      return techList;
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
         var6.printStackTrace();
      }

      return roleIdNameMap;
   }
}
