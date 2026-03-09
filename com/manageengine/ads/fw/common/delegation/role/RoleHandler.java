package com.manageengine.ads.fw.common.delegation.role;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.product.ProductAdapter;
import com.manageengine.ads.fw.common.user.RoleAdapter;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class RoleHandler {
   private static final Logger LOGGER = Logger.getLogger(RoleHandler.class.getName());
   private static RoleListener userRoleInterface;
   private static RoleAdapter roleAdapter;
   private static ProductAdapter productAdapter;

   public static RoleListener getUserRoleInterface() {
      return userRoleInterface;
   }

   private static void getUpdatedActionList(JSONArray actionList) throws Exception {
      List<Long> actions = JSONUtil.convertJSONArrayToListOfLong(actionList);
      DataObject dataObject = getAllActionsDo();

      for (int i = 0; i < actions.size(); i++) {
         Long actionID = actions.get(i);
         Iterator<?> impliedActions = dataObject.getRows("ADSImpliedAction", new Criteria(Column.getColumn("ADSImpliedAction", "ACTION_ID"), actionID, 0));
         if (impliedActions.hasNext()) {
            while (impliedActions.hasNext()) {
               Row r = (Row)impliedActions.next();
               Long impliedAction = (Long)r.get("IMPLIED_ACTION_ID");
               if (!actions.contains(impliedAction)) {
                  actions.add(impliedAction);
                  actionList.put(impliedAction);
               }
            }
         }
      }
   }

   public static boolean createRole(JSONObject roleDetails) {
      try {
         if (userRoleInterface.preInvokeForCreate(roleDetails)) {
            LOGGER.log(Level.INFO, "UserRoleInterface returned true");
            Locale locale = getLocale(roleDetails);
            ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);
            if (doesRoleExist(roleDetails.getString("ROLE_NAME"), locale)) {
               roleDetails.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.user_role.duplicate"));
               return false;
            }

            JSONArray actions = roleDetails.getJSONArray("ACTIONS");
            if (actions.length() == 0) {
               roleDetails.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.user_role.role_without_action"));
               return false;
            }

            getUpdatedActionList(actions);
            DataObject dataObject = new WritableDataObject();
            Row adsRole = new Row("ADSRoles");
            adsRole.set("ROLE_NAME", roleDetails.getString("ROLE_NAME"));
            adsRole.set("ROLE_DESCRIPTION", roleDetails.optString("ROLE_DESCRIPTION", null));
            adsRole.set("CREATION_TIME", System.currentTimeMillis());
            dataObject.addRow(adsRole);

            for (int i = 0; i < actions.length(); i++) {
               Row roleActionMap = new Row("ADSRoleVsActions");
               roleActionMap.set("ROLE_ID", adsRole.get("ROLE_ID"));
               roleActionMap.set("ACTION_ID", actions.getLong(i));
               dataObject.addRow(roleActionMap);
            }

            ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().add(dataObject);
            LOGGER.log(Level.INFO, "New user role[{0}] created at {1}", new Object[]{roleDetails.getString("ROLE_NAME"), System.currentTimeMillis()});
            roleDetails.put("ROLE_ID", dataObject.getFirstValue("ADSRoles", "ROLE_ID"));
            userRoleInterface.postInvokeForCreate(roleDetails);
            return true;
         }

         LOGGER.log(Level.INFO, "UserRoleInterface returned false");
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.createRole: ", (Throwable)var8);
      }

      return false;
   }

   public static boolean modifyRole(JSONObject roleDetails) {
      try {
         if (userRoleInterface.preInvokeForModify(roleDetails)) {
            Locale locale = getLocale(roleDetails);
            ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);
            JSONArray actions = roleDetails.getJSONArray("ACTIONS");
            if (actions.length() == 0) {
               roleDetails.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.user_role.role_without_action"));
               return false;
            }

            getUpdatedActionList(actions);
            Long roleId = roleDetails.getLong("ROLE_ID");
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSRoles"));
            selectQuery.addJoin(new Join("ADSRoles", "ADSRoleVsActions", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
            selectQuery.addSelectColumn(Column.getColumn(null, "*"));
            selectQuery.setCriteria(new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 0));
            DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
            Row roleRow = dataObject.getFirstRow("ADSRoles");
            String oldRoleName = productAdapter.getTranslatedText("DELEGATION", (String)roleRow.get("ROLE_NAME"), getLocale(roleDetails));
            String roleName = roleDetails.getString("ROLE_NAME");
            if (!oldRoleName.equalsIgnoreCase(roleName) && doesRoleExist(roleName, locale)) {
               roleDetails.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.user_role.duplicate"));
               return false;
            }

            boolean areActionsUpdated = false;
            Iterator<?> oldActionsItr = dataObject.getRows("ADSRoleVsActions");
            Set<Long> oldActions = new HashSet<>();

            while (oldActionsItr.hasNext()) {
               Row oldAction = (Row)oldActionsItr.next();
               oldActions.add((Long)oldAction.get("ACTION_ID"));
            }

            roleDetails.put("OLD_ROLE_NAME", oldRoleName);
            roleRow.set("ROLE_NAME", roleName);
            roleRow.set("ROLE_DESCRIPTION", roleDetails.optString("ROLE_DESCRIPTION", null));
            roleRow.set("MODIFIED_TIME", System.currentTimeMillis());
            dataObject.updateRow(roleRow);

            for (int i = 0; i < actions.length(); i++) {
               Long actionId = actions.getLong(i);
               if (!oldActions.contains(actionId)) {
                  Row mapping = new Row("ADSRoleVsActions");
                  mapping.set("ROLE_ID", roleId);
                  mapping.set("ACTION_ID", actions.get(i));
                  dataObject.addRow(mapping);
                  areActionsUpdated = true;
               } else {
                  oldActions.remove(actionId);
               }
            }

            if (!oldActions.isEmpty()) {
               dataObject.deleteRows("ADSRoleVsActions", new Criteria(Column.getColumn("ADSRoleVsActions", "ACTION_ID"), oldActions.toArray(), 8));
               areActionsUpdated = true;
            }

            ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().update(dataObject);
            roleDetails.put("ARE_ACTIONS_UPDATED", areActionsUpdated);
            userRoleInterface.postInvokeForModify(roleDetails);
            LOGGER.log(Level.INFO, "User role[{0}] updated to {1} at {2}", new Object[]{oldRoleName, roleName, System.currentTimeMillis()});
            return true;
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.modifyRole: ", (Throwable)var16);
      }

      return false;
   }

   public static boolean deleteRole(Long roleId) {
      try {
         String roleName = getRoleName(roleId, I18NUtil.getDefaultLocale());
         JSONObject params = new JSONObject();
         params.put("ROLE_ID", roleId);
         params.put("ROLE_NAME", roleName);
         if (userRoleInterface.preInvokeForDelete(params)) {
            if (doTechniciansExist(roleId)) {
               return false;
            }

            Criteria criteria = new Criteria(Column.getColumn("ADSRoles", "ROLE_ID"), roleId, 0);
            ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().delete(criteria);
            LOGGER.log(Level.INFO, "User role[{0}] deleted at {1}", new Object[]{roleName, System.currentTimeMillis()});
            userRoleInterface.postInvokeForDelete(params);
            return true;
         }

         LOGGER.log(Level.INFO, "User role interface returned false for delete operation of role id {0}", roleId);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.deleteRole: ", (Throwable)var4);
      }

      return false;
   }

   public static boolean copyRole(JSONObject roleDetails) {
      try {
         Long roleId = roleDetails.getLong("ROLE_ID");
         if (userRoleInterface.preInvokeForCopy(roleDetails)) {
            Locale locale = getLocale(roleDetails);
            ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSRoles"));
            selectQuery.addJoin(new Join("ADSRoles", "ADSRoleVsActions", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
            selectQuery.addSelectColumn(Column.getColumn(null, "*"));
            selectQuery.setCriteria(new Criteria(Column.getColumn("ADSRoles", "ROLE_ID"), roleId, 0));
            DataObject baseRoleDO = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
            Row baseRoleRow = baseRoleDO.getFirstRow("ADSRoles");
            DataObject newRoleDo = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().constructDataObject();
            Row newRoleRow = new Row("ADSRoles");
            String baseRoleName = productAdapter.getTranslatedText("DELEGATION", (String)baseRoleRow.get("ROLE_NAME"), I18NUtil.getDefaultLocale());
            String copiedRoleName = resourceBundle.handleGetObject("ads.user_role.copy_of_role", new String[]{baseRoleName});

            while (doesRoleExist(copiedRoleName, locale) && copiedRoleName.length() <= 250) {
               copiedRoleName = resourceBundle.handleGetObject("ads.user_role.copy_of_role", new String[]{copiedRoleName});
            }

            if (copiedRoleName.length() > 250) {
               roleDetails.put("eSTATUS", resourceBundle.getString("ads.statuscode.displaytext.user_role.name_length_exceeded"));
               return false;
            }

            newRoleRow.set("ROLE_NAME", copiedRoleName);
            newRoleRow.set("ROLE_DESCRIPTION", baseRoleRow.get("ROLE_DESCRIPTION"));
            newRoleRow.set("CREATION_TIME", System.currentTimeMillis());
            newRoleDo.addRow(newRoleRow);
            Iterator<?> roleActions = baseRoleDO.getRows("ADSRoleVsActions");

            while (roleActions.hasNext()) {
               Row roleAction = (Row)roleActions.next();
               Row newAction = new Row("ADSRoleVsActions");
               newAction.set("ROLE_ID", newRoleRow.get("ROLE_ID"));
               newAction.set("ACTION_ID", roleAction.get("ACTION_ID"));
               newRoleDo.addRow(newAction);
            }

            ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().add(newRoleDo);
            LOGGER.log(Level.INFO, "User role[{0}] copied to {1} at {2}", new Object[]{baseRoleName, copiedRoleName, System.currentTimeMillis()});
            roleDetails.put("COPIED_ROLE_ID", newRoleDo.getFirstValue("ADSRoles", "ROLE_ID"));
            roleDetails.put("ROLE_NAME", baseRoleName);
            roleDetails.put("COPIED_ROLE_NAME", copiedRoleName);
            userRoleInterface.postInvokeForCopy(roleDetails);
            return true;
         }

         LOGGER.log(Level.INFO, "User role interface returned false for copy operation of role id {0}", roleId);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.copyRole: ", (Throwable)var14);
      }

      return false;
   }

   public static JSONObject getRole(Long roleId) {
      JSONObject role = new JSONObject();

      try {
         JSONObject roleInfo = new JSONObject();
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSRoles"));
         selectQuery.addJoin(new Join("ADSRoles", "ADSRoleVsActions", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2));
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSRoles", "ROLE_ID"), roleId, 0));
         DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
         Row roleRow = dataObject.getFirstRow("ADSRoles");
         Locale locale = I18NUtil.getDefaultLocale();
         roleInfo.put("ROLE_NAME", productAdapter.getTranslatedText("DELEGATION", (String)roleRow.get("ROLE_NAME"), locale));
         String description = (String)roleRow.get("ROLE_DESCRIPTION");
         if (description != null) {
            roleInfo.put("ROLE_DESCRIPTION", productAdapter.getTranslatedText("DELEGATION", description, locale));
         }

         JSONArray roleActions = new JSONArray();
         Iterator<?> actionRows = dataObject.getRows("ADSRoleVsActions");

         while (actionRows.hasNext()) {
            Row actionRow = (Row)actionRows.next();
            roleActions.put(actionRow.get("ACTION_ID"));
         }

         roleInfo.put("ACTIONS", roleActions);
         return roleInfo;
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getRole: ", (Throwable)var11);
         return role;
      }
   }

   public static JSONArray getAllRoles() {
      JSONArray roles = new JSONArray();

      try {
         DataObject dobj = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get("ADSRoles", (Criteria)null);
         Iterator iterator = dobj.getRows("ADSRoles");
         TableDefinition adsRoles = MetaDataUtil.getTableDefinitionByName("ADSRoles");
         List<String> adsRoleColumns = adsRoles.getColumnNames();

         while (iterator.hasNext()) {
            Row role = (Row)iterator.next();
            JSONObject roleObject = new JSONObject();

            for (String col : adsRoleColumns) {
               roleObject.put(col, role.get(col));
            }

            Locale locale = I18NUtil.getDefaultLocale();
            roleObject.put("DISPLAY_NAME", productAdapter.getTranslatedText("DELEGATION", roleObject.getString("ROLE_NAME"), locale));
            String desc = roleObject.optString("ROLE_DESCRIPTION", null);
            if (desc != null) {
               roleObject.put("ROLE_DESCRIPTION", productAdapter.getTranslatedText("DELEGATION", roleObject.getString("ROLE_DESCRIPTION"), locale));
            }

            roles.put(roleObject);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getAllRoles: ", (Throwable)var9);
      }

      return roles;
   }

   public static DataObject getRoleActionDO(Criteria criteria, String... actionFilterTables) {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSActions"));
         selectQuery.addSelectColumn(Column.getColumn("ADSActions", "*"));
         Join join = new Join("ADSActions", "ADSRoleVsActions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2);
         SortColumn parentIdSort = new SortColumn(Column.getColumn("ADSActions", "PARENT_ACTION_ID"), true);
         SortColumn prioritySort = new SortColumn(Column.getColumn("ADSActions", "PRIORITY"), true);
         List sortColumns = new ArrayList();
         sortColumns.add(parentIdSort);
         sortColumns.add(prioritySort);
         selectQuery.setCriteria(criteria);
         selectQuery.addJoin(join);
         if (actionFilterTables.length > 0) {
            for (String filterTable : actionFilterTables) {
               Join filterJoin = new Join("ADSActions", filterTable, new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2);
               selectQuery.addJoin(filterJoin);
            }
         }

         selectQuery.addSortColumns(sortColumns);
         return ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getRoleActionDO: ", (Throwable)var12);
         return null;
      }
   }

   public static JSONArray getRoleActionsList(Criteria criteria) {
      JSONArray roleActions = new JSONArray();

      try {
         DataObject dobj = getRoleActionDO(criteria);
         Iterator iterator = dobj.getRows("ADSActions");
         TableDefinition adsActions = MetaDataUtil.getTableDefinitionByName("ADSActions");
         List<String> adsActionColumns = adsActions.getColumnNames();

         while (iterator.hasNext()) {
            Row roleAction = (Row)iterator.next();
            JSONObject roleActionObject = new JSONObject();

            for (String col : adsActionColumns) {
               roleActionObject.put(col, roleAction.get(col));
            }

            roleActions.put(roleActionObject);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getRoleActionsList: ", (Throwable)var10);
      }

      return roleActions;
   }

   public static JSONArray getRoleActionsList(Long roleId, Long parentActionId, Long actionTypeId) {
      Criteria criteria = new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSActions", "PARENT_ACTION_ID"), parentActionId, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("ADSActions", "ACTION_TYPE_ID"), actionTypeId, 0));
      return getRoleActionsList(criteria);
   }

   public static JSONArray getRoleActionsList(Long roleId, Long parentActionId) {
      Criteria criteria = new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSActions", "PARENT_ACTION_ID"), parentActionId, 0));
      return getRoleActionsList(criteria);
   }

   public static JSONArray getRoleActionsList(Long roleId) {
      Criteria criteria = new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 0);
      return getRoleActionsList(criteria);
   }

   public static JSONObject getRoleActionsTree(Criteria criteria, String... actionFilterTables) {
      JSONObject roleActions = new JSONObject();

      try {
         DataObject dobj = getRoleActionDO(criteria, actionFilterTables);
         Iterator iterator = dobj.getRows("ADSActions");
         TableDefinition adsActions = MetaDataUtil.getTableDefinitionByName("ADSActions");
         List<String> adsActionColumns = adsActions.getColumnNames();

         while (iterator.hasNext()) {
            Row action = (Row)iterator.next();
            if (action.get("ACTION_TYPE_ID") != null) {
               String actionTypeId = ((Long)action.get("ACTION_TYPE_ID")).toString();
               JSONArray actions;
               if (roleActions.has(actionTypeId)) {
                  actions = roleActions.getJSONArray(actionTypeId);
               } else {
                  actions = new JSONArray();
               }

               JSONObject actionObject = new JSONObject();

               for (String col : adsActionColumns) {
                  actionObject.put(col, action.get(col));
               }

               actions.put(actions.length(), actionObject);
               roleActions.put(actionTypeId, actions);
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getRoleActionsTree: ", (Throwable)var13);
      }

      return roleActions;
   }

   public static JSONObject getRoleActionsTreeWithScope(Long roleId) {
      JSONObject roleActions = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 0);
         DataObject dobj = getRoleActionDO(criteria);
         Iterator iterator = dobj.getRows("ADSActions");
         DataObject scopeObj = CommonUtil.getPersistence().get("ADSRoleVsActions", criteria);
         JSONObject scopeDetails = JSONUtil.getTableDataAsJSON(scopeObj, "ADSRoleVsActions", "ACTION_ID");
         JSONObject actionTypes = getActionTypes();
         roleActions = new JSONObject() {
            public JSONObject put(String key, Object value) throws JSONException {
               if (this.has(key)) {
                  JSONObject tempJSON = this.getJSONObject(key);
                  JSONObject newVal = new JSONObject(String.valueOf(value));
                  String actionName = (String)newVal.keys().next();
                  tempJSON.put(actionName, newVal.getString(actionName));
                  return super.put(key, tempJSON);
               } else {
                  return super.put(key, value);
               }
            }
         };

         while (iterator.hasNext()) {
            Row action = (Row)iterator.next();
            if (action.get("ACTION_TYPE_ID") != null) {
               Long actionTypeId = (Long)action.get("ACTION_TYPE_ID");
               String actionTypeName = actionTypes.getString(actionTypeId.toString());
               JSONObject newAction = new JSONObject();
               String scope = scopeDetails.getJSONObject(((Long)action.get("ACTION_ID")).toString()).getBoolean("IS_READ_ONLY") ? "READ" : "WRITE";
               newAction.put((String)action.get("ACTION_NAME"), scope);
               roleActions.put(actionTypeName, newAction);
            }
         }

         Iterator<String> keys = actionTypes.keys();

         while (keys.hasNext()) {
            String actionType = actionTypes.getString(keys.next());
            if (!roleActions.has(actionType)) {
               roleActions.put(actionType, new JSONObject());
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getRoleActionsTreeWithScope :", (Throwable)var13);
      }

      return roleActions;
   }

   public static JSONObject getRoleActionsTree(Long roleId, Long parentActionId) {
      Criteria criteria = new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSActions", "PARENT_ACTION_ID"), parentActionId, 0));
      return getRoleActionsTree(criteria);
   }

   public static JSONObject getRoleActionsTree(Long roleId) {
      Criteria criteria = new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 0);
      return getRoleActionsTree(criteria);
   }

   public static JSONObject getRoleActionsTreeByEndPointId(Long roleId, Long... endPointId) {
      Criteria roleCriteria = new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 0);
      Criteria endpointCriteria = new Criteria(Column.getColumn("ADSActionVsEndpoints", "ENDPOINT_ID"), endPointId, 8);
      return getRoleActionsTree(roleCriteria.and(endpointCriteria), "ADSActionVsEndpoints");
   }

   public static JSONArray getAllActions() {
      JSONArray actions = new JSONArray();

      try {
         DataObject dataObject = getAllActionsDo();
         if (dataObject != null && !dataObject.isEmpty()) {
            dataObject.sortRows("ADSActions", new SortColumn[]{new SortColumn("ADSActions", "PRIORITY", true)});
            Criteria levelOneCriteria = new Criteria(Column.getColumn("ADSActions", "PARENT_ACTION_ID"), null, 0);
            Iterator<?> levelOneItr = dataObject.getRows("ADSActions", levelOneCriteria);

            while (levelOneItr.hasNext()) {
               Row levelOneRow = (Row)levelOneItr.next();
               JSONObject levelOneJSON = JSONUtil.rowToJSON(levelOneRow);
               levelOneJSON.put("DISPLAY_NAME", I18N.getInstance().getBundle().getString(levelOneJSON.getString("DISPLAY_NAME")));
               Iterator<?> impliedActions = dataObject.getRows(
                  "ADSImpliedAction", new Criteria(Column.getColumn("ADSImpliedAction", "ACTION_ID"), levelOneRow.get("ACTION_ID"), 0)
               );
               Iterator<?> dependentActions = dataObject.getRows(
                  "ADSImpliedAction", new Criteria(Column.getColumn("ADSImpliedAction", "IMPLIED_ACTION_ID"), levelOneRow.get("ACTION_ID"), 0)
               );
               if (impliedActions.hasNext()) {
                  JSONArray impliedActionsJSON = new JSONArray();

                  while (impliedActions.hasNext()) {
                     Row r = (Row)impliedActions.next();
                     impliedActionsJSON.put(r.get("IMPLIED_ACTION_ID"));
                  }

                  levelOneJSON.put("IMPLIED_ACTIONS", impliedActionsJSON);
               }

               if (dependentActions.hasNext()) {
                  JSONArray dependentActionsJSON = new JSONArray();

                  while (dependentActions.hasNext()) {
                     Row r = (Row)dependentActions.next();
                     dependentActionsJSON.put(r.get("ACTION_ID"));
                  }

                  levelOneJSON.put("DEPENDANT_ACTIONS", dependentActionsJSON);
               }

               JSONArray children = getChildren(levelOneJSON, dataObject);
               levelOneJSON.put("SUB_MENU", children);
               levelOneJSON.put("DEPTH", children.getJSONObject(0).getInt("DEPTH") + 1);
               actions.put(levelOneJSON);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getAllActions: ", (Throwable)var10);
      }

      return actions;
   }

   private static JSONArray getChildren(JSONObject parent, DataObject dataObject) throws Exception {
      JSONArray children = new JSONArray();
      Iterator<?> childrenIter = dataObject.getRows(
         "ADSActions", new Criteria(Column.getColumn("ADSActions", "PARENT_ACTION_ID"), parent.optString("ACTION_ID"), 0)
      );
      if (childrenIter.hasNext()) {
         while (childrenIter.hasNext()) {
            Row childrenRow = (Row)childrenIter.next();
            JSONObject childrenJSON = JSONUtil.rowToJSON(childrenRow);
            childrenJSON.put("DISPLAY_NAME", I18N.getInstance().getBundle().getString(childrenJSON.getString("DISPLAY_NAME")));
            Iterator<?> impliedActions = dataObject.getRows(
               "ADSImpliedAction", new Criteria(Column.getColumn("ADSImpliedAction", "ACTION_ID"), childrenRow.get("ACTION_ID"), 0)
            );
            Iterator<?> dependentActions = dataObject.getRows(
               "ADSImpliedAction", new Criteria(Column.getColumn("ADSImpliedAction", "IMPLIED_ACTION_ID"), childrenRow.get("ACTION_ID"), 0)
            );
            if (impliedActions.hasNext()) {
               JSONArray impliedActionsJSON = new JSONArray();

               while (impliedActions.hasNext()) {
                  Row r = (Row)impliedActions.next();
                  impliedActionsJSON.put(r.get("IMPLIED_ACTION_ID"));
               }

               childrenJSON.put("IMPLIED_ACTIONS", impliedActionsJSON);
            }

            if (dependentActions.hasNext()) {
               JSONArray dependentActionsJSON = new JSONArray();

               while (dependentActions.hasNext()) {
                  Row r = (Row)dependentActions.next();
                  dependentActionsJSON.put(r.get("ACTION_ID"));
               }

               childrenJSON.put("DEPENDANT_ACTIONS", dependentActionsJSON);
            }

            JSONArray grandChildren = getChildren(childrenJSON, dataObject);
            if (grandChildren.length() > 0) {
               childrenJSON.put("SUB_MENU", grandChildren);
               childrenJSON.put("DEPTH", grandChildren.getJSONObject(0).getInt("DEPTH") + 1);
            } else {
               childrenJSON.put("DEPTH", 0);
            }

            children.put(childrenJSON);
         }
      }

      return children;
   }

   public static DataObject getAllActionsDo() throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSActions"));
      selectQuery.addJoin(new Join("ADSActions", "ADSImpliedAction", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 1));
      roleAdapter.finalizeActionSelectQuery(selectQuery);
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      return ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
   }

   public static JSONArray getAssociatedTechs(Long roleId) throws DataAccessException {
      return roleAdapter.getAssociatedTechs(roleId);
   }

   public static String getRoleName(Long roleId, Locale locale) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSRoles"));
      selectQuery.addSelectColumn(Column.getColumn("ADSRoles", "ROLE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSRoles", "ROLE_NAME"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSRoles", "ROLE_ID"), roleId, 0));
      DataObject roleObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
      return !roleObject.isEmpty() ? productAdapter.getTranslatedText("DELEGATION", (String)roleObject.getFirstValue("ADSRoles", "ROLE_NAME"), locale) : null;
   }

   private static boolean doTechniciansExist(Long roleId) throws Exception {
      DataObject dataObject = ObjectFactory.getInstance()
         .getDBAdapter()
         .getPersistenceObject()
         .get("ADSTechnicianDelegatedRoles", new Criteria(Column.getColumn("ADSTechnicianDelegatedRoles", "ROLE_ID"), roleId, 0));
      return !dataObject.isEmpty();
   }

   private static boolean doesRoleExist(String roleName, Locale locale) throws Exception {
      DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get("ADSRoles", (Criteria)null);
      Iterator<?> roles = dataObject.getRows("ADSRoles");

      while (roles.hasNext()) {
         Row role = (Row)roles.next();
         String existingRoleName = productAdapter.getTranslatedText("DELEGATION", (String)role.get("ROLE_NAME"), locale);
         if (existingRoleName.equalsIgnoreCase(roleName)) {
            return true;
         }
      }

      return false;
   }

   private static Locale getLocale(JSONObject requestObj) {
      Locale locale = (Locale)requestObj.opt("LOCALE");
      if (locale == null) {
         locale = I18NUtil.getDefaultLocale();
      }

      return locale;
   }

   public static boolean isRoleBasedAuthorizationEnabled() {
      try {
         return ObjectFactory.getInstance().getFeatureAdapter().isEnabled("ROLE_BASED_AUTHORIZATION");
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking authorization enabled for a specific role", (Throwable)var1);
         return false;
      }
   }

   public static void getActionAPIs(HashMap<Long, HashMap<Long, String>> roleMap) {
      Connection connection = null;
      DataSet dataSet = null;

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSRoles", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator<Row> iter = dO.getRows("ADSRoles");

            while (iter.hasNext()) {
               HashMap<Long, String> roleAPIs = new HashMap<>();
               Row roleRow = iter.next();
               Long roleID = (Long)roleRow.get("ROLE_ID");
               Criteria roleCri = new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleID, 0);
               SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSActions"));
               selectQuery.addJoin(new Join("ADSActions", "ADSRoleVsActions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2));
               selectQuery.addJoin(new Join("ADSActions", "ADSActionVsAPI", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2));
               selectQuery.addSelectColumn(Column.getColumn("ADSActionVsAPI", "*"));
               selectQuery.addSelectColumn(Column.getColumn("ADSRoleVsActions", "*"));
               selectQuery.setCriteria(roleCri);
               connection = DBUtilHandler.getRelationalAPI().getConnection();
               dataSet = DBUtilHandler.executeQuery(selectQuery, connection);

               while (dataSet.next()) {
                  Long apiId = (Long)dataSet.getValue("API_ID");
                  String scope = dataSet.getValue("IS_READ_ONLY") ? "READ" : "WRITE";
                  if (!roleAPIs.containsKey(apiId) || roleAPIs.containsKey(apiId) && roleAPIs.get(apiId).equalsIgnoreCase("READ")) {
                     roleAPIs.put(apiId, scope);
                  }
               }

               roleMap.put(roleID, roleAPIs);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getActionAPIs :", (Throwable)var15);
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }
   }

   public static JSONObject getActionTypes() {
      JSONObject actionTypes = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSActionTypes", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator<Row> iter = dO.getRows("ADSActionTypes");

            while (iter.hasNext()) {
               Row actionRow = iter.next();
               actionTypes.put(actionRow.get("TYPE_ID").toString(), actionRow.get("TYPE_NAME"));
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getActionTypes :", (Throwable)var4);
      }

      return actionTypes;
   }

   public static JSONArray getActionName(String apiID) {
      JSONArray actionNames = new JSONArray();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSActionVsAPI", "API_ID"), apiID, 0);
         Iterator adsActionDetails = DBUtil.getRows("ADSActions", criteria);

         while (adsActionDetails.hasNext()) {
            Row row = (Row)adsActionDetails.next();
            actionNames.put(row.get("ACTION_NAME"));
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while getting action ID", (Throwable)var5);
      }

      return actionNames;
   }

   public static JSONArray getDelegatedRoleAccounts(String actionName) {
      JSONArray delegatedAccounts = new JSONArray();

      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("ADSActions"));
         selectQuery.addJoin(new Join("ADSActions", "ADSRoleVsActions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2));
         selectQuery.addSelectColumn(Column.getColumn("ADSRoleVsActions", "ACTION_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSRoleVsActions", "ROLE_ID"));
         Criteria criteria = new Criteria(Column.getColumn("ADSActions", "ACTION_NAME"), actionName, 0);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null) {
            Iterator iterator = dataObject.getRows("ADSRoleVsActions");

            while (iterator.hasNext()) {
               Row actionsRow = (Row)iterator.next();
               Long roleId = (Long)actionsRow.get("ROLE_ID");
               JSONArray associatedTechnicians = getAssociatedTechs(roleId);

               for (int i = 0; i < associatedTechnicians.length(); i++) {
                  delegatedAccounts.put(associatedTechnicians.get(i));
               }
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception at RoleHandler.getDelegatedRoleAccounts :", (Throwable)var10);
      }

      return delegatedAccounts;
   }

   static {
      try {
         userRoleInterface = ObjectFactory.getInstance().getRoleListener();
         roleAdapter = ObjectFactory.getInstance().getRoleAdapter();
         productAdapter = ObjectFactory.getInstance().getProductAdapter();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while executing static block of RoleHandler", (Throwable)var1);
      }
   }
}
