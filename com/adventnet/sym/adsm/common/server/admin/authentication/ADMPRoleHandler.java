package com.adventnet.sym.adsm.common.server.admin.authentication;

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
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Logger;

public class ADMPRoleHandler {
   private static Logger logger = Logger.getLogger(ADMPRoleHandler.class.getName());
   public static DataObject defaultAdminDO = null;
   public static final int SELF_SERVICE_TAB = 27;

   public static boolean isRoleExists(String roleName) {
      boolean isExists = true;

      try {
         Criteria criteria = new Criteria(new Column("ADMPRoles", "ADMP_ROLE_NAME"), roleName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADMPRoles", criteria);
         if (dataObject.isEmpty()) {
            isExists = false;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return isExists;
   }

   public static void saveADMPRole(String name, String desc, String[] actions, String[] userActions) {
      UniqueValueHolder uniqueValueHolder = null;

      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADMPRoles");
         row.set("ADMP_ROLE_NAME", name);
         row.set("ADMP_ROLE_DESCRIPTION", desc);
         row.set("CREATION_TIME", System.currentTimeMillis());
         row.set("MODIFIED_TIME", System.currentTimeMillis());
         uniqueValueHolder = (UniqueValueHolder)row.get("ADMP_ROLE_ID");
         dataObject.addRow(row);
         updateDO(dataObject, uniqueValueHolder, actions);
         updateDO(dataObject, uniqueValueHolder, userActions);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static ArrayList getADMPRoles() {
      ArrayList arrayList = new ArrayList();

      try {
         Criteria criteria = new Criteria(new Column("ADMPRoles", "ADMP_ROLE_ID"), 10000, 1);
         DataObject rolesDO = CommonUtil.getPersistence().get("ADMPRoles", criteria);
         DataObject loginDO = CommonUtil.getPersistence().get("AaaLogin", (Row)null);
         Iterator iterator = rolesDO.getRows("ADMPRoles");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Hashtable hashtable = new Hashtable();
            Long roleID = (Long)row.get("ADMP_ROLE_ID");
            hashtable.put("ADMP_ROLE_ID", roleID);
            hashtable.put("ADMP_ROLE_NAME", row.get("ADMP_ROLE_NAME"));
            arrayList.add(hashtable);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return arrayList;
   }

   public static boolean checkTerminalService(String[] actionIds) {
      boolean checkTerminal = false;

      try {
         DataObject dataObject = CommonUtil.getPersistence()
            .get("ADMPRolePermissions", new Criteria(new Column("ADMPRolePermissions", "ACTION_ID"), actionIds, 8));
         if (!dataObject.isEmpty()) {
            checkTerminal = true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return checkTerminal;
   }

   public static void updateADMPRole(Long roleID, String name, String desc, String[] actions, String[] userActions) {
      try {
         Criteria criteria = new Criteria(new Column("ADMPRoles", "ADMP_ROLE_ID"), roleID, 0);
         DataObject updateDataObject = CommonUtil.getPersistence().get("ADMPRoles", criteria);
         Row row = updateDataObject.getRow("ADMPRoles");
         row.set("ADMP_ROLE_NAME", name);
         row.set("ADMP_ROLE_DESCRIPTION", desc);
         row.set("MODIFIED_TIME", System.currentTimeMillis());
         updateDataObject.updateRow(row);
         CommonUtil.getPersistence().update(updateDataObject);
         DataObject addDataObject = CommonUtil.getPersistence().constructDataObject();
         Criteria deleteCriteria = new Criteria(new Column("ADMPRolePermissions", "ADMP_ROLE_ID"), roleID, 0);
         CommonUtil.getPersistence().delete(deleteCriteria);
         updateDO(addDataObject, roleID, actions);
         updateDO(addDataObject, roleID, userActions);
         CommonUtil.getPersistence().add(addDataObject);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   private static void updateDO(DataObject obj, Object roleID, String[] actions) {
      if (actions != null) {
         for (String str : actions) {
            try {
               Row row2 = new Row("ADMPRolePermissions");
               row2.set("ADMP_ROLE_ID", roleID);
               row2.set("ACTION_ID", new Long(Long.parseLong(str)));
               obj.addRow(row2);
            } catch (Exception var8) {
               var8.printStackTrace();
            }
         }
      }
   }

   private static void updateDO(DataObject obj, Object roleID, String moveFolderId) {
      try {
         Row row2 = new Row("ADMPRolePermissions");
         row2.set("ADMP_ROLE_ID", roleID);
         row2.set("ACTION_ID", new Long(Long.parseLong(moveFolderId)));
         obj.addRow(row2);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void deleteADMPRole(Long roleID) {
      try {
         Criteria criteria = new Criteria(new Column("ADMPRoles", "ADMP_ROLE_ID"), roleID, 0);
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static Hashtable getRoleDetails(Long roleID) {
      Hashtable hashtable = new Hashtable();

      try {
         Criteria criteria = new Criteria(new Column("ADMPRoles", "ADMP_ROLE_ID"), roleID, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADMPRoles", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("ADMPRoles");
            hashtable.put("ADMP_ROLE_ID", row.get("ADMP_ROLE_ID"));
            hashtable.put("ADMP_ROLE_NAME", row.get("ADMP_ROLE_NAME"));
            hashtable.put("ADMP_ROLE_DESCRIPTION", row.get("ADMP_ROLE_DESCRIPTION"));
            hashtable.put("ADMP_ROLE_ACTIONS", getRoleActionsObj(roleID));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return hashtable;
   }

   public static DataObject getRoleActionsObj(Long roleID) {
      DataObject dataObject = null;

      try {
         Criteria criteria = new Criteria(new Column("ADMPRolePermissions", "ADMP_ROLE_ID"), roleID, 0);
         dataObject = CommonUtil.getPersistence().get("ADMPRolePermissions", criteria);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return dataObject;
   }

   public static ArrayList<Long> getRoleActions(Long roleID) {
      ArrayList<Long> methodsList = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(new Column("ADMPRolePermissions", "ADMP_ROLE_ID"), roleID, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADMPRolePermissions", criteria);
         Iterator iterator = dataObject.getRows("ADMPRolePermissions");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            methodsList.add((Long)row.get("ACTION_ID"));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return methodsList;
   }

   public static Long getRoleIdForUser(Long loginId) {
      Long roleId = 1L;

      try {
         Criteria criteria = new Criteria(new Column("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADMPUsersRoleMapping", criteria);
         Row row = dataObject.getRow("ADMPUsersRoleMapping");
         roleId = (Long)row.get("ADMP_ROLE_ID");
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return roleId;
   }

   public static ArrayList<Properties> getTabsForRole(Long loginId) {
      return getTabsForRole(loginId, null, null);
   }

   public static ArrayList<Properties> getTabsForRole(Long loginId, Long policyId) {
      return getTabsForRole(loginId, policyId, null);
   }

   public static ArrayList<Properties> getTabsForRole(Long loginId, Long policyId, ArrayList adsspRoles) {
      ArrayList<Properties> tabList = new ArrayList<>();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = DomainHandler.getDomainName(loginId, "LOGIN_ID");
         Table table = new Table("ADMPTotalTabs");
         Table joinTable = new Table("ADSSPRolePermissions");
         SelectQuery query = new SelectQueryImpl(table);
         Join join = new Join(table, joinTable, new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2);
         query.addJoin(join);
         Criteria criteria = null;
         if (adsspRoles != null && adsspRoles.size() != 0) {
            Table rolesTable = new Table("ADMPRoles");
            Join roleJoin = new Join(joinTable, rolesTable, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
            query.addJoin(roleJoin);
            Column roleNameColumn = new Column("ADMPRoles", "ADMP_ROLE_NAME");
            criteria = new Criteria(roleNameColumn, adsspRoles.toArray(), 8);
            query.addSelectColumn(roleNameColumn);
         } else {
            Table userRolesTable = new Table("ADMPUsersRoleMapping");
            Join roleJoin = new Join(joinTable, userRolesTable, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
            query.addJoin(roleJoin);
            Column idColumn = new Column("ADMPUsersRoleMapping", "LOGIN_ID");
            criteria = new Criteria(idColumn, loginId, 0);
            query.addSelectColumn(idColumn);
         }

         Column tabsPriorityColumn = new Column("ADMPTotalTabs", "PRIORITY_ID");
         if (domainName == null || domainName.equals("ADSelfService Plus Authentication") || policyId == null || policyId == -1L) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADMPTotalTabs", "ACTION_ID"), 27, 1));
         }

         if (criteria != null) {
            query.setCriteria(criteria);
         }

         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_ID"));
         query.addSelectColumn(tabsPriorityColumn);
         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_DISPLAY_NAME"));
         query.addSelectColumn(new Column("ADMPTotalTabs", "TAB_URL"));
         query.addSortColumn(new SortColumn(tabsPriorityColumn, true));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            Properties properties = new Properties();
            properties.setProperty("displayName", dataSet.getValue("TAB_DISPLAY_NAME").toString());
            properties.setProperty("id", dataSet.getValue("TAB_ID").toString());
            properties.setProperty("url", dataSet.getValue("TAB_URL").toString());
            tabList.add(properties);
         }

         tabList = LicenseUtil.arrangeTabs(tabList);
      } catch (Exception var23) {
         var23.printStackTrace();
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var22) {
         }
      }

      return tabList;
   }

   @Deprecated
   public static boolean isADSSPUser(Long loginId) {
      return ADSSPRoleHandler.isADSSPUser(loginId);
   }

   @Deprecated
   public static boolean isAdminUser(Long loginId) {
      return ADSSPRoleHandler.isAdminUser(loginId);
   }

   @Deprecated
   public static Long[] getModifyIds(Long roleId, Integer[] bets) {
      return ADSSPRoleHandler.getModifyIds(roleId, bets);
   }

   @Deprecated
   public static Long[] getActions(Long policyId, ArrayList<Hashtable> methodDetailsList, String tableName, String columnName) {
      return ADSSPRoleHandler.getActions(policyId, methodDetailsList, tableName, columnName);
   }

   public static int noOfHelpDesk() {
      int count = -1;

      try {
         Criteria criteria = new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000, 1);
         DataObject obj = CommonUtil.getPersistence().get("ADMPUsersRoleMapping", criteria);
         if (!obj.isEmpty()) {
            for (Iterator it = obj.getRows("ADMPUsersRoleMapping"); it.hasNext(); count++) {
               Row r = (Row)it.next();
               Long id = (Long)r.get("ADMP_ROLE_ID");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return count;
   }

   public static ArrayList getSubIds(Long parentId) {
      ArrayList actionList = new ArrayList();

      try {
         Criteria crit = new Criteria(new Column("ADMPActionDetails", "PARENT_ID"), parentId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADMPActionDetails", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADMPActionDetails");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long actionId = (Long)r.get("ACTION_ID");
               actionList.add(actionId);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return actionList;
   }

   @Deprecated
   public static Boolean isDefaultAdmin(Long loginId) {
      return ADSSPRoleHandler.isDefaultAdmin(loginId);
   }
}
