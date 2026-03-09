package com.manageengine.ads.fw.onpremise.delegation;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PasswordException;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.delegation.TechnicianInterface;
import com.manageengine.ads.fw.common.delegation.role.RoleConstants;
import com.manageengine.ads.fw.common.delegation.role.RoleHandler;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TechnicianHandler implements TechnicianInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static HashMap<Long, HashMap<String, HashMap>> delegationSyncModuleDetails = null;

   public static DataObject getAccountDO(JSONObject technicianDetails) throws Exception {
      String domainName = technicianDetails.optString("DOMAIN_NAME", null);
      String loginName = technicianDetails.optString("LOGIN_NAME", null);
      Long roleId = technicianDetails.getLong("ROLE_ID");
      Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false);
      crit = DBUtil.andCriteria(crit, new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
      DataObject dataObj = getUsersDO(crit, 1);
      boolean enrolledUser = false;
      if (dataObj.size("ADSTechnicianDelegatedRoles") > 0) {
         throw new Exception("ads.fw.delegation.technician_already_exists");
      } else {
         if (dataObj.size("AaaUser") > 0) {
            enrolledUser = true;
         }

         WritableDataObject dobj = new WritableDataObject();
         if (enrolledUser) {
            Row userRow = dataObj.getFirstRow("AaaUser");
            deleteTechnician((Long)userRow.get("USER_ID"));
         }

         Row userRow = new Row("AaaUser");
         userRow.set("FIRST_NAME", technicianDetails.optString("FIRST_NAME", loginName));
         userRow.set("MIDDLE_NAME", technicianDetails.optString("MIDDLE_NAME", null));
         userRow.set("LAST_NAME", technicianDetails.optString("LAST_NAME", null));
         if (technicianDetails.has("DESCRIPTION")) {
            userRow.set("DESCRIPTION", technicianDetails.optString("DESCRIPTION", null));
         }

         dobj.addRow(userRow);
         Row loginRow = new Row("AaaLogin");
         loginRow.set("NAME", loginName);
         loginRow.set("USER_ID", userRow.get("USER_ID"));
         loginRow.set("DOMAINNAME", domainName);
         dobj.addRow(loginRow);
         Row accRow = new Row("AaaAccount");
         accRow.set("SERVICE_ID", AuthUtil.getServiceId("System"));
         accRow.set("ACCOUNTPROFILE_ID", AuthUtil.getAccountProfileId("Profile 2"));
         accRow.set("LOGIN_ID", (UniqueValueHolder)loginRow.get("LOGIN_ID"));
         Row passwordRow = new Row("AaaPassword");
         passwordRow.set("PASSWDPROFILE_ID", AuthUtil.getPasswordProfileId("Profile 2"));
         if (!CommonUtil.getApplicationDomainName().equals(domainName)) {
            passwordRow.set("PASSWORD", "Ads@360");
         } else {
            passwordRow.set("PASSWORD", technicianDetails.optString("PASSWORD", null));
         }

         dobj.addRow(passwordRow);
         Row accPassRow = new Row("AaaAccPassword");
         accPassRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
         accPassRow.set("PASSWORD_ID", passwordRow.get("PASSWORD_ID"));
         dobj.addRow(accPassRow);
         dobj.addRow(accRow);
         Row accOwnerProfileRow = new Row("AaaAccOwnerProfile");
         accOwnerProfileRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
         accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", getNoOfSubAccounts(roleId));
         dobj.addRow(accOwnerProfileRow);
         JSONArray delegatedDomains = technicianDetails.getJSONArray("DELEGATED_DOMAINS");
         if (delegatedDomains.length() == 0) {
            Row userRoleMap = new Row("ADSTechnicianDelegatedRoles");
            userRoleMap.set("ROLE_ID", roleId);
            userRoleMap.set("USER_ID", userRow.get("USER_ID"));
            userRoleMap.set("DOMAIN_NAME", "ads.fw.delegation.all_domains");
            dobj.addRow(userRoleMap);
         } else {
            for (int i = 0; i < delegatedDomains.length(); i++) {
               Row userRoleMap = new Row("ADSTechnicianDelegatedRoles");
               userRoleMap.set("ROLE_ID", roleId);
               userRoleMap.set("USER_ID", userRow.get("USER_ID"));
               userRoleMap.set("DOMAIN_NAME", delegatedDomains.getString(i));
               dobj.addRow(userRoleMap);
            }
         }

         return dobj;
      }
   }

   public static Long createTechnician(JSONObject technicianDetails) throws Exception {
      DataObject accountDO = AuthUtil.createUserAccount(getAccountDO(technicianDetails));
      String domainName = technicianDetails.optString("DOMAIN_NAME", null);
      String loginName = technicianDetails.optString("LOGIN_NAME", null);
      logger.log(Level.INFO, "Successfully Created Account for HelpDesk user : {0} of {1} domain", new Object[]{loginName, domainName});
      Row userRow = accountDO.getFirstRow("AaaUser");
      return (Long)userRow.get("USER_ID");
   }

   public static boolean delegateDomainRoles(Long userId, JSONObject rolesOfDelegatedDomains) throws Exception {
      DataObject dobj = CommonUtil.getPersistence().constructDataObject();
      JSONArray delegatedRoles = rolesOfDelegatedDomains.getJSONArray("DELEGATED_DOMAIN_ROLES");

      for (int i = 0; i < delegatedRoles.length(); i++) {
         JSONObject delegatedRole = delegatedRoles.getJSONObject(i);
         Row roleOfDelegatedDomain = new Row("ADSTechnicianDelegatedRoles");
         roleOfDelegatedDomain.set("USER_ID", userId);
         roleOfDelegatedDomain.set("ROLE_ID", delegatedRole.get("ROLE_ID"));
         roleOfDelegatedDomain.set("DOMAIN_NAME", delegatedRole.get("DOMAIN_NAME"));
         dobj.addRow(roleOfDelegatedDomain);
      }

      CommonUtil.getPersistence().add(dobj);
      updateAccountOwnerProfile(userId, rolesOfDelegatedDomains);
      return true;
   }

   public static void updateAccountOwnerProfile(Long userId, JSONObject rolesOfDelegatedDomains) {
      try {
         Table baseTable = Table.getTable("AaaLogin");
         Table joinTable = Table.getTable("AaaAccount");
         Table accOwnerProfileTable = Table.getTable("AaaAccOwnerProfile");
         SelectQuery query = new SelectQueryImpl(baseTable);
         query.addJoin(new Join(baseTable, joinTable, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         query.addJoin(new Join(joinTable, accOwnerProfileTable, new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2));
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0);
         query.setCriteria(criteria);
         query.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dbObj = CommonUtil.getPersistence().get(query);
         if (!dbObj.isEmpty()) {
            int noOfSubAccounts = 0;
            JSONArray delegatedRoles = rolesOfDelegatedDomains.getJSONArray("DELEGATED_DOMAIN_ROLES");

            for (int i = 0; i < delegatedRoles.length(); i++) {
               JSONObject delegatedRole = delegatedRoles.getJSONObject(i);
               noOfSubAccounts = getNoOfSubAccounts(delegatedRole.getLong("ROLE_ID"));
               if (noOfSubAccounts != 0) {
                  break;
               }
            }

            Row accOwnerProfileRow = dbObj.getFirstRow("AaaAccOwnerProfile");
            accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", noOfSubAccounts);
            dbObj.updateRow(accOwnerProfileRow);
            CommonUtil.getPersistence().update(dbObj);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception at TechnicianHandler.updateAccountOwnerProfile :{0}", var12.getMessage());
      }
   }

   public static int getNoOfSubAccounts(Long roleId) throws Exception {
      int noOfSubAccounts = 0;
      JSONObject adsRole = RoleHandler.getRole(roleId);

      for (String superAdminRole : RoleConstants.SUPER_ADMIN_ROLES) {
         if (adsRole.optString("ROLE_NAME").equals(superAdminRole)) {
            noOfSubAccounts = -1;
            break;
         }
      }

      return noOfSubAccounts;
   }

   public static boolean removeDelegatedRoles(Long userId) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("ADSTechnicianDelegatedRoles", "USER_ID"), userId, 0);
      CommonUtil.getPersistence().delete(crit);
      return true;
   }

   public static boolean modifyTechnician(Long userId, JSONObject rolesOfDelegatedDomains) throws Exception {
      if (isLoggedOnUser(userId)) {
         throw new Exception("ads.fw.delegation.cannot_modify_logged_on_user");
      } else {
         removeDelegatedRoles(userId);
         delegateDomainRoles(userId, rolesOfDelegatedDomains);
         return true;
      }
   }

   public static boolean deleteTechnician(Long userId, boolean... flags) throws Exception {
      if (isLoggedOnUser(userId)) {
         throw new Exception("ads.fw.delegation.cannot_delete_logged_on_user");
      } else {
         DataObject deleterow = CommonUtil.getPersistence().get("AaaUser", (Criteria)null);
         Criteria criteria = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 0);
         deleterow.deleteRows("AaaUser", criteria);
         CommonUtil.getPersistence(flags).update(deleterow);
         return true;
      }
   }

   public static JSONArray getDelegatedDomainRoles(Long userId) {
      JSONArray delegatedDomainRoles = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 0);
         DataObject dbObj = getUsersDO(crit, 2);
         Iterator deletegatedRoles = dbObj.getRows("ADSTechnicianDelegatedRoles");

         while (deletegatedRoles.hasNext()) {
            Row row = (Row)deletegatedRoles.next();
            JSONObject domainRole = new JSONObject();
            Long roleId = (Long)row.get("ROLE_ID");
            domainRole.put("ROLE_ID", roleId);
            Criteria roleCriteria = new Criteria(Column.getColumn("ADSRoles", "ROLE_ID"), roleId, 0);
            Row role = dbObj.getRow("ADSRoles", roleCriteria);
            domainRole.put("ROLE_NAME", (String)role.get("ROLE_NAME"));
            domainRole.put("DOMAIN_NAME", (String)row.get("DOMAIN_NAME"));
            delegatedDomainRoles.put(domainRole);
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception at TechnicianHandler.getDelegatedDomainRoles :{0}", var10.getMessage());
      }

      return delegatedDomainRoles;
   }

   public static List getUserRolesName(JSONArray roleIds) {
      List rolesName = new ArrayList();

      try {
         Criteria crit = null;
         Row row = null;

         for (int i = 0; i < roleIds.length(); i++) {
            crit = new Criteria(Column.getColumn("ADSRoles", "ROLE_ID"), roleIds.getLong(i), 0);
            row = DBUtil.getFirstRow("ADSRoles", crit);
            if (row != null) {
               rolesName.add(row.get("ROLE_NAME"));
            } else {
               crit = new Criteria(Column.getColumn("AaaRole", "ROLE_ID"), roleIds.getLong(i), 0);
               row = DBUtil.getFirstRow("AaaRole", crit);
               if (row != null) {
                  rolesName.add(row.get("NAME"));
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception at getUserRolesName :{0}", var5.getMessage());
      }

      return rolesName;
   }

   public static JSONObject getDelegatedAuthorizedRoles(Long userId) {
      JSONObject userRoleObj = new JSONObject();
      JSONArray delegatedRoles = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 0);
         DataObject dbObj = getUsersDO(crit, 2);
         Iterator deletegatedRoles;
         if (CommonUtil.getPersistence().get("ADSTechnicianDelegatedRoles", (Criteria)null).isEmpty()) {
            deletegatedRoles = dbObj.getRows("AaaAuthorizedRole");
         } else {
            deletegatedRoles = dbObj.getRows("ADSTechnicianDelegatedRoles");
         }

         while (deletegatedRoles.hasNext()) {
            Row row = (Row)deletegatedRoles.next();
            delegatedRoles.put((Long)row.get("ROLE_ID"));
         }

         userRoleObj.put("ROLE_IDS", delegatedRoles);
         userRoleObj.put("ROLE_NAMES", getUserRolesName(delegatedRoles));
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception at getDelegatedAuthorizedRoles :{0}", var7.getMessage());
      }

      return userRoleObj;
   }

   public static void addorUpdateTechnicianRoles(String roleName, String oldroleName, Long productId) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSComponentRoles"));
      selectQuery.addJoin(new Join("ADSComponentRoles", "ADSComponentRolesVsProducts", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1));
      selectQuery.addJoin(
         new Join("ADSComponentRoles", "ADSTechnicianVsComponentRoles", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1)
      );
      selectQuery.addJoin(new Join("ADSTechnicianVsComponentRoles", "ADSTechnicianVsProducts", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1));
      selectQuery.addJoin(new Join("ADSTechnicianVsProducts", "ADSTechnicianVsDelegations", new String[]{"TECHNICIAN_ID"}, new String[]{"TECHNICIAN_ID"}, 1));
      selectQuery.addJoin(
         new Join(
            "ADSTechnicianVsDelegations",
            "ADSTechnicianDelegationsVsComponentRoles",
            new String[]{"TECHNICIAN_VS_DELEGATION_ID"},
            new String[]{"TECHNICIAN_VS_DELEGATION_ID"},
            1
         )
      );
      boolean isDeleteoldrole = false;
      boolean isDeleteoldrolemapping = false;
      Criteria newRolecriteria = new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_NAME"), roleName, 0);
      Criteria oldRoleCriteria = null;
      if (oldroleName != null && !oldroleName.equals("null") && !oldroleName.equals("") && !oldroleName.equals(roleName)) {
         oldRoleCriteria = new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_NAME"), oldroleName, 0);
      }

      selectQuery.addSelectColumn(Column.getColumn("ADSComponentRoles", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSComponentRolesVsProducts", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianVsComponentRoles", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianVsProducts", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianVsDelegations", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianDelegationsVsComponentRoles", "*"));
      selectQuery.setCriteria(DBUtil.orCriteria(newRolecriteria, oldRoleCriteria));
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      Row oldroleRow = dataObject.getRow("ADSComponentRoles", oldRoleCriteria);
      Row newRoleRow = dataObject.getRow("ADSComponentRoles", newRolecriteria);
      Row roleVsCurrentProductRow = null;
      if (oldroleRow != null && oldRoleCriteria != null) {
         Criteria productCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "PRODUCT_ID"), productId, 0);
         Criteria roleCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "COMPONENT_ROLE_ID"), oldroleRow.get("COMPONENT_ROLE_ID"), 0);
         roleVsCurrentProductRow = dataObject.getRow("ADSComponentRolesVsProducts", DBUtil.andCriteria(productCriteria, roleCriteria));
         Row roleVsOtherProductRow = dataObject.getRow("ADSComponentRolesVsProducts", DBUtil.andCriteria(productCriteria.negate(), roleCriteria));
         if (roleVsOtherProductRow != null) {
            if (roleVsCurrentProductRow != null) {
               isDeleteoldrolemapping = true;
            }
         } else if (roleVsCurrentProductRow != null) {
            if (newRoleRow == null) {
               oldroleRow.set("COMPONENT_ROLE_NAME", roleName);
               dataObject.updateRow(oldroleRow);
               CommonUtil.getPersistence().update(dataObject);
               return;
            }

            isDeleteoldrolemapping = true;
            isDeleteoldrole = true;
         }
      }

      if (newRoleRow == null) {
         Row technicianRolesRow = new Row("ADSComponentRoles");
         technicianRolesRow.set("COMPONENT_ROLE_NAME", roleName);
         dataObject.addRow(technicianRolesRow);
         Row rolesVsProductsRow = new Row("ADSComponentRolesVsProducts");
         rolesVsProductsRow.set("COMPONENT_ROLE_ID", technicianRolesRow.get("COMPONENT_ROLE_ID"));
         rolesVsProductsRow.set("PRODUCT_ID", productId);
         dataObject.addRow(rolesVsProductsRow);
         Object roleId = technicianRolesRow.get("COMPONENT_ROLE_ID");
         if (isDeleteoldrolemapping) {
            handleRoleMapping(dataObject, isDeleteoldrole, roleVsCurrentProductRow, oldroleRow, roleId, productId);
         }

         CommonUtil.getPersistence().update(dataObject);
      } else {
         Criteria productCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "PRODUCT_ID"), productId, 0);
         Criteria roleCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "COMPONENT_ROLE_ID"), newRoleRow.get("COMPONENT_ROLE_ID"), 0);
         Row roleVsCurrProductRow = dataObject.getRow("ADSComponentRolesVsProducts", DBUtil.andCriteria(productCriteria, roleCriteria));
         Row roleVsOtherProductRow = dataObject.getRow("ADSComponentRolesVsProducts", DBUtil.andCriteria(productCriteria.negate(), roleCriteria));
         if (roleVsCurrProductRow != null) {
            logger.log(Level.INFO, "Role already present , skipping addition" + roleName);
         } else {
            Long roleId = (Long)newRoleRow.get("COMPONENT_ROLE_ID");
            Row rolesVsProductsRow = new Row("ADSComponentRolesVsProducts");
            rolesVsProductsRow.set("COMPONENT_ROLE_ID", roleId);
            rolesVsProductsRow.set("PRODUCT_ID", productId);
            dataObject.addRow(rolesVsProductsRow);
            if (isDeleteoldrolemapping) {
               handleRoleMapping(dataObject, isDeleteoldrole, roleVsCurrentProductRow, oldroleRow, roleId, productId);
            }

            CommonUtil.getPersistence().update(dataObject);
         }
      }
   }

   public static void handleRoleMapping(
      DataObject dataObject, boolean isDeleteOldRole, Row roleVsCurrentProductRow, Row oldroleRow, Object roleId, Long productId
   ) throws DataAccessException {
      Iterator iterator = dataObject.getRows("ADSTechnicianVsProducts", new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), productId, 0));
      ArrayList technicianIdList = new ArrayList();

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         technicianIdList.add(row.get("TECHNICIAN_ID"));
      }

      Criteria technicianCriteria = new Criteria(Column.getColumn("ADSTechnicianVsComponentRoles", "TECHNICIAN_ID"), technicianIdList.toArray(), 8);
      Criteria roleCriteria = new Criteria(Column.getColumn("ADSTechnicianVsComponentRoles", "COMPONENT_ROLE_ID"), oldroleRow.get("COMPONENT_ROLE_ID"), 0);
      iterator = dataObject.getRows("ADSTechnicianVsComponentRoles", DBUtil.andCriteria(technicianCriteria, roleCriteria));

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         row.set("COMPONENT_ROLE_ID", roleId);
         dataObject.updateRow(row);
      }

      iterator = dataObject.getRows(
         "ADSTechnicianVsDelegations", new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), technicianIdList.toArray(), 8)
      );
      ArrayList delegationvsroleIdList = new ArrayList();

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         delegationvsroleIdList.add(row.get("TECHNICIAN_VS_DELEGATION_ID"));
      }

      roleCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegationsVsComponentRoles", "COMPONENT_ROLE_ID"), oldroleRow.get("COMPONENT_ROLE_ID"), 0);
      roleCriteria = DBUtil.andCriteria(
         roleCriteria,
         new Criteria(Column.getColumn("ADSTechnicianDelegationsVsComponentRoles", "TECHNICIAN_VS_DELEGATION_ID"), delegationvsroleIdList.toArray(), 8)
      );
      iterator = dataObject.getRows("ADSTechnicianDelegationsVsComponentRoles", roleCriteria);

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         row.set("COMPONENT_ROLE_ID", roleId);
         dataObject.updateRow(row);
      }

      dataObject.deleteRow(roleVsCurrentProductRow);
      if (isDeleteOldRole) {
         dataObject.deleteRow(oldroleRow);
      }
   }

   public static void deleteTechnicianRoles(String roleName, Long productId) throws DataAccessException {
      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSComponentRolesVsProducts");
      deleteQuery.addJoin(new Join("ADSComponentRolesVsProducts", "ADSComponentRoles", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1));
      Criteria roleCriteria = new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_NAME"), roleName, 0);
      Criteria productCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "PRODUCT_ID"), productId, 0);
      deleteQuery.setCriteria(DBUtil.andCriteria(roleCriteria, productCriteria));
      CommonUtil.getPersistence().delete(deleteQuery);
      deleteQuery = new DeleteQueryImpl("ADSComponentRoles");
      deleteQuery.addJoin(new Join("ADSComponentRoles", "ADSComponentRolesVsProducts", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1));
      roleCriteria = new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_NAME"), roleName, 0);
      productCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "PRODUCT_ID"), null, 0);
      deleteQuery.setCriteria(DBUtil.andCriteria(roleCriteria, productCriteria));
      CommonUtil.getPersistence().delete(deleteQuery);
   }

   public static void addorUpdateTechnicianDelegation(String delegationName, String olddelegationName, String delegationType, Long productId) throws DataAccessException {
      SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSDelegationTypes"));
      selectQuery.addJoin(new Join("ADSDelegationTypes", "ADSTechnicianDelegations", new String[]{"DELEGATION_TYPE_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1));
      selectQuery.addJoin(
         new Join("ADSTechnicianDelegations", "ADSTechnicianDelegationVsProducts", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1)
      );
      selectQuery.addSelectColumn(Column.getColumn("ADSDelegationTypes", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianDelegations", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianDelegationVsProducts", "*"));
      Criteria criteria = new Criteria(Column.getColumn("ADSDelegationTypes", "DELEGATION_TYPE"), delegationType, 0);
      selectQuery.setCriteria(criteria);
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      WritableDataObject writableDataObject = new WritableDataObject();
      if (dataObject.isEmpty()) {
         logger.log(Level.INFO, "Unknown Delegation Type synced");
      } else {
         criteria = new Criteria(
            Column.getColumn("ADSTechnicianDelegations", "DELEGATION_ENTRY"),
            olddelegationName != null && !olddelegationName.equals("null") ? olddelegationName : delegationName,
            0
         );
         Row delegationTypeRow = dataObject.getFirstRow("ADSDelegationTypes");
         Long delegationTypeId = (Long)delegationTypeRow.get("DELEGATION_TYPE_ID");
         Row delegationRow = dataObject.getRow("ADSTechnicianDelegations", criteria);
         if (delegationRow == null) {
            delegationRow = new Row("ADSTechnicianDelegations");
            delegationRow.set("DELEGATION_TYPE_ID", delegationTypeId);
            delegationRow.set("DELEGATION_ENTRY", delegationName);
            writableDataObject.addRow(delegationRow);
            Row delegationVsProductRow = new Row("ADSTechnicianDelegationVsProducts");
            delegationVsProductRow.set("DELEGATION_ID", delegationRow.get("DELEGATION_ID"));
            delegationVsProductRow.set("PRODUCT_ID", productId);
            writableDataObject.addRow(delegationVsProductRow);
            CommonUtil.getPersistence().update(writableDataObject);
         } else {
            Criteria productCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegationVsProducts", "PRODUCT_ID"), productId, 0);
            Criteria delegationCriteria = new Criteria(
               Column.getColumn("ADSTechnicianDelegationVsProducts", "DELEGATION_ID"), delegationRow.get("DELEGATION_ID"), 0
            );
            Row delegationVsProductRow = dataObject.getRow("ADSTechnicianDelegationVsProducts", DBUtil.andCriteria(delegationCriteria, productCriteria));
            Row delegationVsOtherProductRow = dataObject.getRow(
               "ADSTechnicianDelegationVsProducts", DBUtil.andCriteria(delegationCriteria, productCriteria.negate())
            );
            if (olddelegationName != null && !olddelegationName.equals("null")) {
               if (delegationVsOtherProductRow == null) {
                  delegationRow.set("DELEGATION_ENTRY", delegationName);
                  dataObject.updateRow(delegationRow);
                  CommonUtil.getPersistence().update(dataObject);
               } else {
                  if (delegationVsProductRow != null) {
                     dataObject.deleteRow(delegationVsProductRow);
                     CommonUtil.getPersistence().update(dataObject);
                  }

                  if (!olddelegationName.equalsIgnoreCase(delegationName)) {
                     delegationRow = new Row("ADSTechnicianDelegations");
                     delegationRow.set("DELEGATION_TYPE_ID", delegationTypeId);
                     delegationRow.set("DELEGATION_ENTRY", delegationName);
                     writableDataObject.addRow(delegationRow);
                  }

                  delegationVsProductRow = new Row("ADSTechnicianDelegationVsProducts");
                  delegationVsProductRow.set("DELEGATION_ID", delegationRow.get("DELEGATION_ID"));
                  delegationVsProductRow.set("PRODUCT_ID", productId);
                  writableDataObject.addRow(delegationVsProductRow);
                  CommonUtil.getPersistence().update(writableDataObject);
               }
            } else if (delegationVsProductRow == null) {
               delegationVsProductRow = new Row("ADSTechnicianDelegationVsProducts");
               delegationVsProductRow.set("DELEGATION_ID", delegationRow.get("DELEGATION_ID"));
               delegationVsProductRow.set("PRODUCT_ID", productId);
               writableDataObject.addRow(delegationVsProductRow);
               CommonUtil.getPersistence().update(writableDataObject);
            } else {
               logger.log(Level.INFO, "Delegation Entry already present : " + delegationName);
            }
         }
      }
   }

   public static void deleteTechnicianDelegation(String delegation_name, String delegation_type, Long productId) throws DataAccessException {
      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSTechnicianDelegationVsProducts");
      deleteQuery.addJoin(
         new Join("ADSTechnicianDelegationVsProducts", "ADSTechnicianDelegations", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1)
      );
      deleteQuery.addJoin(new Join("ADSTechnicianDelegations", "ADSDelegationTypes", new String[]{"DELEGATION_TYPE_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1));
      Criteria delegationTypeCriteria = new Criteria(Column.getColumn("ADSDelegationTypes", "DELEGATION_TYPE"), delegation_type, 0);
      Criteria delegationEntryCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegations", "DELEGATION_ENTRY"), delegation_name, 0);
      Criteria productCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegationVsProducts", "PRODUCT_ID"), productId, 0);
      deleteQuery.setCriteria(DBUtil.andCriteria(delegationEntryCriteria, delegationTypeCriteria, productCriteria));
      CommonUtil.getPersistence().delete(deleteQuery);
      deleteQuery = new DeleteQueryImpl("ADSTechnicianDelegations");
      deleteQuery.addJoin(
         new Join("ADSTechnicianDelegations", "ADSTechnicianDelegationVsProducts", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1)
      );
      deleteQuery.addJoin(new Join("ADSTechnicianDelegations", "ADSDelegationTypes", new String[]{"DELEGATION_TYPE_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1));
      delegationTypeCriteria = new Criteria(Column.getColumn("ADSDelegationTypes", "DELEGATION_TYPE"), delegation_type, 0);
      delegationEntryCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegations", "DELEGATION_ENTRY"), delegation_name, 0);
      productCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegationVsProducts", "PRODUCT_ID"), null, 0);
      deleteQuery.setCriteria(DBUtil.andCriteria(delegationEntryCriteria, delegationTypeCriteria, productCriteria));
      CommonUtil.getPersistence().delete(deleteQuery);
   }

   public static void deleteProductTechnician(String userName, String domainName, Long productId, boolean isproductUser) throws DataAccessException, JSONException {
      if (isproductUser) {
         domainName = CommonUtil.getApplicationDomainName();
      } else {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
      }

      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSTechnicianVsProducts");
      deleteQuery.addJoin(new Join("ADSTechnicianVsProducts", "AaaUser", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      deleteQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0, false);
      criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
      criteria = criteria.and(new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), productId, 0));
      deleteQuery.setCriteria(criteria);
      CommonUtil.getPersistence().delete(deleteQuery);
   }

   public static void updateProductTechnicianStatus(String userName, String domainName, boolean isProductuser, String status, Long productId) throws DataAccessException {
      if (isProductuser) {
         domainName = CommonUtil.getApplicationDomainName();
      } else {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
      }

      UpdateQuery updateQuery = new UpdateQueryImpl("ADSTechnicianVsProducts");
      updateQuery.addJoin(new Join("ADSTechnicianVsProducts", "AaaUser", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      updateQuery.addJoin(new Join("AaaUser", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      Criteria criteria = DBUtil.andCriteria(
         new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0, false),
         new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0),
         new Criteria(Column.getColumn("ADSTechnicianVsProducts", "PRODUCT_ID"), productId, 0)
      );
      updateQuery.setUpdateColumn("TECHNICIAN_STATUS", status);
      updateQuery.setCriteria(criteria);
      CommonUtil.getPersistence().update(updateQuery);
   }

   public static void updateTechnicianStatus(String action, Long[] technicianIdArray) throws DataAccessException {
      UpdateQuery updateQuery = new UpdateQueryImpl("AaaUserStatus");
      updateQuery.addJoin(new Join("AaaUserStatus", "AaaLogin", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      updateQuery.setCriteria(new Criteria(Column.getColumn("AaaLogin", "USER_ID"), technicianIdArray, 8));
      updateQuery.setUpdateColumn("STATUS", action);
      CommonUtil.getPersistence().update(updateQuery);
      if (action.equals("DISABLED")) {
         TechnicianUtil.inValidateAllActiveSessions(technicianIdArray);
         if (FeatureUtil.isFeatureEnabled("API_EXPOSE")) {
            ADSAuthTokenHandler.revokeAccountTokens(technicianIdArray);
         }
      }
   }

   @Override
   public JSONArray getDelegatedRoles(Long userId) {
      JSONArray delegatedRoles = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 0);
         DataObject dbObj = getUsersDO(crit, 2);
         Iterator deletegatedRoles;
         if (CommonUtil.getPersistence().get("ADSTechnicianDelegatedRoles", (Criteria)null).isEmpty()) {
            deletegatedRoles = dbObj.getRows("AaaAuthorizedRole");
         } else {
            deletegatedRoles = dbObj.getRows("ADSTechnicianDelegatedRoles");
         }

         while (deletegatedRoles.hasNext()) {
            Row row = (Row)deletegatedRoles.next();
            delegatedRoles.put((Long)row.get("ROLE_ID"));
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception at TechnicianHandler.getDelegatedRoles :{0}", var7.getMessage());
      }

      return delegatedRoles;
   }

   public static JSONArray getTechnicians() {
      JSONArray technicians = new JSONArray();

      try {
         DataObject dbObj = getUsersDO((Criteria)null, 2);
         Iterator it = dbObj.getRows("AaaUser");

         while (it.hasNext()) {
            Row aaaUserRow = (Row)it.next();
            Long userId = (Long)aaaUserRow.get("USER_ID");
            Row aaaLoginRow = dbObj.getRow("AaaLogin", new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0));
            Criteria criteria = new Criteria(Column.getColumn("ADSTechnicianDelegatedRoles", "USER_ID"), userId, 0);
            Iterator deletegatedRoles = dbObj.getRows("ADSTechnicianDelegatedRoles", criteria);
            JSONObject technician = new JSONObject();
            technician.put("USER_ID", userId);
            technician.put("NAME", aaaLoginRow.get("NAME"));
            technician.put("DOMAIN_NAME", aaaLoginRow.get("DOMAINNAME"));
            JSONArray delegatedDomainRoles = new JSONArray();

            while (deletegatedRoles.hasNext()) {
               Row row = (Row)deletegatedRoles.next();
               JSONObject domainRole = new JSONObject();
               Long roleId = (Long)row.get("ROLE_ID");
               domainRole.put("ROLE_ID", roleId);
               Criteria roleCriteria = new Criteria(Column.getColumn("ADSRoles", "ROLE_ID"), roleId, 0);
               Row role = dbObj.getRow("ADSRoles", roleCriteria);
               domainRole.put("ROLE_NAME", (String)role.get("ROLE_NAME"));
               domainRole.put("DOMAIN_NAME", (String)row.get("DOMAIN_NAME"));
               delegatedDomainRoles.put(domainRole);
            }

            technician.put("DELEGATED_DOMAIN_ROLES", delegatedDomainRoles);
            technicians.put(technician);
         }
      } catch (Exception var15) {
         logger.log(Level.INFO, "Exception at TechnicianHandler.getTechnicians :{0}", var15.getMessage());
      }

      return technicians;
   }

   public static int getTechniciansCount() {
      try {
         DataObject dObj = getUsersDO((Criteria)null, 2);
         return dObj.size("AaaUser");
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception at TechnicianHandler.getTechniciansCount :{0}", var1.getMessage());
         return 0;
      }
   }

   public static boolean isLoggedOnUser(Long userId) {
      Credential cred = AuthUtil.getUserCredential();
      return cred.getUserId().equals(userId);
   }

   private static DataObject getUsersDO(Criteria criteria, int joinType) {
      DataObject dbObj = null;

      try {
         Table baseTable = Table.getTable("AaaUser");
         Table joinTable = Table.getTable("AaaLogin");
         SelectQuery query = new SelectQueryImpl(baseTable);
         if (CommonUtil.getPersistence().get("ADSTechnicianDelegatedRoles", (Criteria)null).isEmpty()) {
            Table accTable = Table.getTable("AaaAccount");
            Table roleMapTable = Table.getTable("AaaAuthorizedRole");
            Table roleTable = Table.getTable("AaaRole");
            query.addJoin(new Join(baseTable, joinTable, new String[]{"USER_ID"}, new String[]{"USER_ID"}, joinType));
            query.addJoin(new Join(joinTable, accTable, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, joinType));
            query.addJoin(new Join(accTable, roleMapTable, new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, joinType));
            query.addJoin(new Join(roleMapTable, roleTable, new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, joinType));
         } else {
            Table roleMapTable = Table.getTable("ADSTechnicianDelegatedRoles");
            Table roleTable = Table.getTable("ADSRoles");
            query.addJoin(new Join(baseTable, joinTable, new String[]{"USER_ID"}, new String[]{"USER_ID"}, joinType));
            query.addJoin(new Join(baseTable, roleMapTable, new String[]{"USER_ID"}, new String[]{"USER_ID"}, joinType));
            query.addJoin(new Join(roleMapTable, roleTable, new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, joinType));
         }

         query.addSortColumn(new SortColumn(Column.getColumn("AaaUser", "USER_ID"), true));
         if (criteria != null) {
            query.setCriteria(criteria);
         }

         query.addSelectColumn(Column.getColumn(null, "*"));
         dbObj = CommonUtil.getPersistence().get(query);
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception at TechnicianHandler.getUsersDO :{0}", var9.getMessage());
      }

      return dbObj;
   }

   public static boolean isDomainUser(Long userId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), CommonUtil.getApplicationDomainName(), 0));
      return CommonUtil.getPersistence().get("AaaLogin", criteria).isEmpty();
   }

   public static void addOrUpdateProductTechnician(
      String userName, String domainName, Long autherisedRoleId, String password, String emailId, String description
   ) throws DataAccessException, PasswordException, JSONException {
      if (domainName.equals("PRODUCT_AUTHENTICATION")) {
         domainName = CommonUtil.getApplicationDomainName();
      }

      DataObject dataObject = TechnicianUtil.getTechnicianDO(userName, domainName);
      if (dataObject.isEmpty()) {
         DataObject var7 = new WritableDataObject();
         adduserDetails(userName, domainName, var7, autherisedRoleId, password, emailId, description);
         AuthUtil.createUserAccount(var7);
      } else {
         updateTechnicianDO(userName, domainName, autherisedRoleId, password, emailId, description, dataObject);
         CommonUtil.getPersistence().update(dataObject);
      }
   }

   public static void updateTechnicianDO(
      String userName, String domainName, Long autherisedRoleId, String password, String emailId, String description, DataObject dataObject
   ) throws DataAccessException, PasswordException, JSONException {
      if (autherisedRoleId != null) {
         Row accOwnerProfileRow = dataObject.getFirstRow("AaaAccOwnerProfile");
         if (autherisedRoleId.equals(TechnicianUtil.getAdminUserRoleId())) {
            accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", -1);
         } else {
            accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", 0);
         }

         dataObject.updateRow(accOwnerProfileRow);
         Row row = dataObject.getFirstRow("AaaAuthorizedRole");
         row.set("ROLE_ID", autherisedRoleId);
         dataObject.updateRow(row);
         if (FeatureUtil.isFeatureEnabled("API_EXPOSE")) {
            Long accountId = (Long)dataObject.getFirstRow("AaaAccount").get("ACCOUNT_ID");
            ADSAuthTokenHandler.revokeAccountTokens(accountId);
         }

         Object userId = dataObject.getFirstRow("AaaLogin").get("USER_ID");
         TechnicianUtil.removeAdminUserIdFromList(userId);
      }

      if (password != null) {
         AuthUtil.changePasswordForUser(userName, "System", null, password, domainName);
      }

      if (emailId != null) {
         Row accountinforow = dataObject.getFirstRow("AaaContactInfo");
         accountinforow.set("EMAILID", emailId);
         dataObject.updateRow(accountinforow);
      }

      if (description != null) {
         Row row = dataObject.getFirstRow("AaaUser");
         row.set("DESCRIPTION", description);
         dataObject.updateRow(row);
      }
   }

   protected static void addProductTechnicianDelagationandRolesMapping(
      DataObject userDataObject, JSONObject delegationDetails, Long productId, Object productUserId, boolean isnewUser
   ) throws DataAccessException, JSONException {
      Iterator it = delegationDetails.keys();

      while (it.hasNext()) {
         String delegationType = (String)it.next();
         JSONArray delegationArray = delegationDetails.getJSONArray(delegationType);
         ArrayList<String> rolelist = new ArrayList<>();
         ArrayList<String> delegationList = new ArrayList<>();
         HashMap<String, ArrayList<String>> delegationVsRoleMap = new HashMap<>();
         HashMap roleNametoID = new HashMap();
         if (!(delegationArray.get(0) instanceof JSONObject)) {
            logger.log(Level.SEVERE, "Improper Sync Data -  Roles Data  Delegation Data " + delegationDetails.toString());
            return;
         }

         setDelegationAndRoleObjects(delegationArray, rolelist, delegationList, delegationVsRoleMap);
         Criteria roleCriteia = new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_NAME"), rolelist.toArray(), 8);
         if (!isnewUser) {
            Iterator rows = userDataObject.getRows("ADSTechnicianVsComponentRoles", roleCriteia.negate());

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               if (row.get("TECHNICIAN_ID").equals(productUserId)) {
                  userDataObject.deleteRow(row);
               }
            }
         }

         DataObject dataObject = getRoleDataObject(roleCriteia);
         Iterator rows = dataObject.getRows("ADSComponentRoles");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            Long roleID = (Long)row.get("COMPONENT_ROLE_ID");
            checkandAddProductRoleMappingtoUserDO(userDataObject, dataObject, roleID, productId);
            String roleName = (String)row.get("COMPONENT_ROLE_NAME");
            Row technicianVsRolestRow = new Row("ADSTechnicianVsComponentRoles");
            technicianVsRolestRow.set("TECHNICIAN_ID", productUserId);
            technicianVsRolestRow.set("COMPONENT_ROLE_ID", roleID);
            if (userDataObject.getRow("ADSTechnicianVsComponentRoles", technicianVsRolestRow) == null) {
               userDataObject.addRow(technicianVsRolestRow);
            }

            roleNametoID.put(roleName, roleID);
            rolelist.remove(roleName);
         }

         for (int k = 0; k < rolelist.size(); k++) {
            if (k == 0) {
               logger.log(Level.INFO, "CTM : Role Sync did not happen - adding roles : product -  {0}", productId);
            }

            String roleName = rolelist.get(k);
            Object roleID = addRolesandMappingtoUserDataObject(userDataObject, roleName, productId, productUserId);
            roleNametoID.put(roleName, roleID);
         }

         Criteria delegationCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegations", "DELEGATION_ENTRY"), delegationList.toArray(), 8);
         Criteria delegationtypeCriteria = new Criteria(Column.getColumn("ADSDelegationTypes", "DELEGATION_TYPE"), delegationType, 0);
         Iterator delegationIterator = userDataObject.getRows("ADSTechnicianDelegations", delegationtypeCriteria);

         while (!isnewUser && delegationIterator.hasNext()) {
            Row delegationRow = (Row)delegationIterator.next();
            Long delegationID = (Long)delegationRow.get("DELEGATION_ID");
            String delegation = (String)delegationRow.get("DELEGATION_ENTRY");
            Criteria delegationIdCriteria = new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "DELEGATION_ID"), delegationID, 0);
            delegationIdCriteria = DBUtil.andCriteria(
               delegationIdCriteria, new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productUserId, 0)
            );
            if (!delegationList.contains(delegation)) {
               userDataObject.deleteRows("ADSTechnicianVsDelegations", delegationIdCriteria);
            } else {
               ArrayList delegatedRoles = delegationVsRoleMap.get(delegation);
               Row technicianVsDelegationRow = userDataObject.getRow("ADSTechnicianVsDelegations", delegationIdCriteria);
               Criteria delegationvsRoleCriteria = new Criteria(
                  Column.getColumn("ADSTechnicianDelegationsVsComponentRoles", "TECHNICIAN_VS_DELEGATION_ID"),
                  technicianVsDelegationRow.get("TECHNICIAN_VS_DELEGATION_ID"),
                  0
               );
               Iterator delegationvsRoleIterator = userDataObject.getRows("ADSTechnicianDelegationsVsComponentRoles", delegationvsRoleCriteria);

               while (delegationvsRoleIterator.hasNext()) {
                  Row delegationVsRoleRow = (Row)delegationvsRoleIterator.next();
                  Long roleId = (Long)delegationVsRoleRow.get("COMPONENT_ROLE_ID");
                  String roleName = (String)userDataObject.getRow(
                        "ADSComponentRoles", new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_ID"), roleId, 0)
                     )
                     .get("COMPONENT_ROLE_NAME");
                  if (!delegatedRoles.contains(roleName)) {
                     userDataObject.deleteRow(delegationVsRoleRow);
                  } else {
                     delegatedRoles.remove(roleId);
                  }
               }
            }
         }

         if (delegationList.size() == 1 && delegationList.get(0).equals("ALL_DELEGATIONS")) {
            return;
         }

         dataObject = getDelegationDataObject(delegationtypeCriteria);
         rows = dataObject.getRows("ADSTechnicianDelegations", delegationCriteria);

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            Long delegationID = (Long)row.get("DELEGATION_ID");
            checkandAddProductDelegationMappingtoUserDO(userDataObject, dataObject, delegationID, productId);
            String delegationName = (String)row.get("DELEGATION_ENTRY");
            Row technicianVsDelegationRow = new Row("ADSTechnicianVsDelegations");
            technicianVsDelegationRow.set("TECHNICIAN_ID", productUserId);
            technicianVsDelegationRow.set("DELEGATION_ID", delegationID);
            delegationCriteria = DBUtil.andCriteria(
               new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productUserId, 0),
               new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "DELEGATION_ID"), delegationID, 0)
            );
            if (userDataObject.getRow("ADSTechnicianVsDelegations", delegationCriteria) == null) {
               userDataObject.addRow(technicianVsDelegationRow);
            } else {
               technicianVsDelegationRow = userDataObject.getRow("ADSTechnicianVsDelegations", delegationCriteria);
            }

            addDelegationVsRoleMappingtoUserDO(
               userDataObject, delegationVsRoleMap, delegationName, technicianVsDelegationRow.get("TECHNICIAN_VS_DELEGATION_ID"), roleNametoID
            );
            delegationVsRoleMap.remove(delegationName);
         }

         for (String delegationName : delegationVsRoleMap.keySet()) {
            Row delegationTypeRow = dataObject.getRow("ADSDelegationTypes", delegationtypeCriteria);
            Long delegationTypeId = (Long)delegationTypeRow.get("DELEGATION_TYPE_ID");
            Object technicianVsDelegationID = addDelegationandMappingtoUserDataObject(
               userDataObject, delegationName, delegationTypeId, productId, productUserId
            );
            addDelegationVsRoleMappingtoUserDO(userDataObject, delegationVsRoleMap, delegationName, technicianVsDelegationID, roleNametoID);
         }
      }
   }

   protected static Object adduserDetails(String userName, String domainName, WritableDataObject dobj) throws Exception {
      return adduserDetails(userName, domainName, dobj, TechnicianUtil.getDefaultRoleId(), userName, null, null);
   }

   protected static Object adduserDetails(
      String userName, String domainName, WritableDataObject dobj, Long roleId, String password, String emailID, String description
   ) throws DataAccessException {
      Row userRow = new Row("AaaUser");
      userRow.set("FIRST_NAME", userName);
      if (description != null && !description.equals("")) {
         userRow.set("DESCRIPTION", description);
      } else {
         userRow.set("DESCRIPTION", "ads.centralized_technician.user.no_description");
      }

      dobj.addRow(userRow);
      Object userId = userRow.get("USER_ID");
      Row loginRow = new Row("AaaLogin");
      loginRow.set("NAME", userName);
      loginRow.set("USER_ID", userRow.get("USER_ID"));
      loginRow.set("DOMAINNAME", domainName);
      dobj.addRow(loginRow);
      Row accRow = new Row("AaaAccount");
      accRow.set("SERVICE_ID", AuthUtil.getServiceId("System"));
      accRow.set("ACCOUNTPROFILE_ID", AuthUtil.getAccountProfileId("Profile 2"));
      accRow.set("LOGIN_ID", loginRow.get("LOGIN_ID"));
      Row passwordRow = new Row("AaaPassword");
      passwordRow.set("PASSWORD", password == null ? userName : password);
      passwordRow.set("PASSWDPROFILE_ID", AuthUtil.getPasswordProfileId("Profile 2"));
      dobj.addRow(passwordRow);
      Row accPassRow = new Row("AaaAccPassword");
      accPassRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
      accPassRow.set("PASSWORD_ID", passwordRow.get("PASSWORD_ID"));
      dobj.addRow(accPassRow);
      Row accAuthRow = new Row("AaaAuthorizedRole");
      accAuthRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
      accAuthRow.set("ROLE_ID", roleId);
      dobj.addRow(accAuthRow);
      if (emailID != null) {
         Row accountinforow = new Row("AaaContactInfo");
         accountinforow.set("EMAILID", emailID);
         dobj.addRow(accountinforow);
         Row aaausercontactinfoRow = new Row("AaaUserContactInfo");
         aaausercontactinfoRow.set("USER_ID", userId);
         aaausercontactinfoRow.set("CONTACTINFO_ID", accountinforow.get("CONTACTINFO_ID"));
         dobj.addRow(aaausercontactinfoRow);
      }

      dobj.addRow(accRow);
      Row accOwnerProfileRow = new Row("AaaAccOwnerProfile");
      accOwnerProfileRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
      if (roleId.equals(TechnicianUtil.getAdminUserRoleId())) {
         accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", -1);
      } else {
         accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", 0);
      }

      dobj.addRow(accOwnerProfileRow);
      return userId;
   }

   protected static void addProductTechnicianToDelegationMapping(DataObject userDataObject, JSONObject delegationDetails, Object productUserId, Long productId) throws JSONException, DataAccessException {
      Iterator it = delegationDetails.keys();

      while (it.hasNext()) {
         Criteria delegationCriteria = null;
         Criteria delegationtypeCriteria = null;
         String delegationType = (String)it.next();
         JSONArray delegationArray = delegationDetails.getJSONArray(delegationType);
         ArrayList delegationList = new ArrayList(delegationArray.length());

         for (int j = 0; j < delegationArray.length(); j++) {
            delegationList.add(delegationArray.get(j));
            if (delegationCriteria == null) {
               delegationCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegations", "DELEGATION_ENTRY"), delegationArray.get(j), 0);
            } else {
               delegationCriteria = DBUtil.orCriteria(
                  delegationCriteria, new Criteria(Column.getColumn("ADSTechnicianDelegations", "DELEGATION_ENTRY"), delegationArray.get(j), 0)
               );
            }
         }

         delegationtypeCriteria = new Criteria(Column.getColumn("ADSDelegationTypes", "DELEGATION_TYPE"), delegationType, 0);
         Iterator delegationIterator = userDataObject.getRows("ADSTechnicianDelegations", delegationtypeCriteria);

         while (delegationIterator.hasNext()) {
            Row delegationRow = (Row)delegationIterator.next();
            Long delegationID = (Long)delegationRow.get("DELEGATION_ID");
            String delegation = (String)delegationRow.get("DELEGATION_ENTRY");
            Criteria delegationIdCriteria = new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "DELEGATION_ID"), delegationID, 0);
            delegationIdCriteria = DBUtil.andCriteria(
               delegationIdCriteria, new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productUserId, 0)
            );
            if (!JSONUtil.hasObject(delegationArray, delegation)) {
               userDataObject.deleteRows("ADSTechnicianVsDelegations", delegationIdCriteria);
            }
         }

         if (delegationCriteria != null) {
            DataObject dataObject = getDelegationDataObject(delegationtypeCriteria);
            Iterator rows = dataObject.getRows("ADSTechnicianDelegations", delegationCriteria);

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               Long delegationID = (Long)row.get("DELEGATION_ID");
               delegationList.remove(row.get("DELEGATION_ENTRY"));
               checkandAddProductDelegationMappingtoUserDO(userDataObject, dataObject, delegationID, productId);
               Row technicianVsRolestRow = new Row("ADSTechnicianVsDelegations");
               technicianVsRolestRow.set("TECHNICIAN_ID", productUserId);
               technicianVsRolestRow.set("DELEGATION_ID", delegationID);
               delegationCriteria = DBUtil.andCriteria(
                  new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "TECHNICIAN_ID"), productUserId, 0),
                  new Criteria(Column.getColumn("ADSTechnicianVsDelegations", "DELEGATION_ID"), delegationID, 0)
               );
               if (userDataObject.getRow("ADSTechnicianVsDelegations", delegationCriteria) == null) {
                  userDataObject.addRow(technicianVsRolestRow);
               }
            }

            for (int i = 0; i < delegationList.size(); i++) {
               if (i == 0) {
                  logger.log(Level.INFO, "CTM : Delegation Sync did not happen - adding delegation sync ");
               }

               Row delegationTypeRow = dataObject.getRow("ADSDelegationTypes", delegationtypeCriteria);
               Long delegationTypeId = (Long)delegationTypeRow.get("DELEGATION_TYPE_ID");
               addDelegationandMappingtoUserDataObject(userDataObject, (String)delegationList.get(i), delegationTypeId, productId, productUserId);
            }
         }
      }
   }

   private static DataObject getDelegationDataObject(Criteria delegationtypeCriteria) throws DataAccessException {
      SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSDelegationTypes"));
      selectQuery.addJoin(new Join("ADSDelegationTypes", "ADSTechnicianDelegations", new String[]{"DELEGATION_TYPE_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1));
      selectQuery.addJoin(
         new Join("ADSTechnicianDelegations", "ADSTechnicianDelegationVsProducts", new String[]{"DELEGATION_ID"}, new String[]{"DELEGATION_ID"}, 1)
      );
      selectQuery.addSelectColumn(Column.getColumn("ADSDelegationTypes", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianDelegations", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSTechnicianDelegationVsProducts", "*"));
      selectQuery.setCriteria(delegationtypeCriteria);
      return CommonUtil.getPersistence().get(selectQuery);
   }

   private static void setDelegationAndRoleObjects(
      JSONArray delegationArray, ArrayList<String> rolelist, ArrayList<String> delegationList, HashMap<String, ArrayList<String>> delegationVsRoleMap
   ) {
      for (int j = 0; j < delegationArray.length(); j++) {
         Iterator iterator = delegationArray.getJSONObject(j).keys();

         while (iterator.hasNext()) {
            String delegationName = (String)iterator.next();
            JSONArray roleNames = delegationArray.getJSONObject(j).getJSONArray(delegationName);

            for (int k = 0; k < roleNames.length(); k++) {
               String roleName = roleNames.getString(k);
               if (!rolelist.contains(roleName)) {
                  rolelist.add(roleName);
               }

               if (delegationVsRoleMap.containsKey(delegationName)) {
                  ArrayList delegatedrolelist = delegationVsRoleMap.get(delegationName);
                  delegatedrolelist.add(roleName);
                  delegationVsRoleMap.put(delegationName, delegatedrolelist);
               } else {
                  ArrayList delegatedrolelist = new ArrayList();
                  delegatedrolelist.add(roleName);
                  delegationVsRoleMap.put(delegationName, delegatedrolelist);
               }
            }

            delegationList.add(delegationName);
         }
      }
   }

   protected static void addProductTechnicianToRoleMapping(DataObject userDataObject, JSONArray roleDetails, Object productUserId, Long productId) throws DataAccessException, JSONException {
      ArrayList roleList = new ArrayList(roleDetails.length());
      roleList.add(roleDetails.get(0));
      Criteria roleCriteia = new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_NAME"), roleDetails.get(0), 0);

      for (int j = 1; j < roleDetails.length(); j++) {
         roleList.add(roleDetails.get(j));
         roleCriteia = DBUtil.orCriteria(roleCriteia, new Criteria(Column.getColumn("ADSComponentRoles", "COMPONENT_ROLE_NAME"), roleDetails.get(j), 0));
      }

      Iterator rows = userDataObject.getRows("ADSTechnicianVsComponentRoles", roleCriteia.negate());

      while (rows.hasNext()) {
         Row row = (Row)rows.next();
         if (row.get("TECHNICIAN_ID").equals(productUserId)) {
            userDataObject.deleteRow(row);
         }
      }

      DataObject dataObject = getRoleDataObject(roleCriteia);
      rows = dataObject.getRows("ADSComponentRoles");

      while (rows.hasNext()) {
         Row row = (Row)rows.next();
         roleList.remove(row.get("COMPONENT_ROLE_NAME"));
         Long roleID = (Long)row.get("COMPONENT_ROLE_ID");
         checkandAddProductRoleMappingtoUserDO(userDataObject, dataObject, roleID, productId);
         Row technicianVsRolestRow = new Row("ADSTechnicianVsComponentRoles");
         technicianVsRolestRow.set("TECHNICIAN_ID", productUserId);
         technicianVsRolestRow.set("COMPONENT_ROLE_ID", roleID);
         if (userDataObject.getRow("ADSTechnicianVsComponentRoles", technicianVsRolestRow) == null) {
            userDataObject.addRow(technicianVsRolestRow);
         }
      }

      for (int i = 0; i < roleList.size(); i++) {
         if (i == 0) {
            logger.log(Level.INFO, "CTM : Role Sync did not happen  : product -  {0}", productId);
         }

         String roleName = (String)roleList.get(i);
         addRolesandMappingtoUserDataObject(userDataObject, roleName, productId, productUserId);
      }
   }

   private static void addDelegationVsRoleMappingtoUserDO(
      DataObject userDataObject,
      HashMap<String, ArrayList<String>> delegationVsRoleMap,
      String delegationName,
      Object technicianVsDelegationId,
      HashMap roleNametoID
   ) throws DataAccessException {
      for (String roleName : delegationVsRoleMap.get(delegationName)) {
         Row technicianDelegationVsRolestRow = new Row("ADSTechnicianDelegationsVsComponentRoles");
         technicianDelegationVsRolestRow.set("TECHNICIAN_VS_DELEGATION_ID", technicianVsDelegationId);
         technicianDelegationVsRolestRow.set("COMPONENT_ROLE_ID", roleNametoID.get(roleName));
         if (userDataObject.getRow("ADSTechnicianDelegationsVsComponentRoles", technicianDelegationVsRolestRow) == null) {
            userDataObject.addRow(technicianDelegationVsRolestRow);
         }
      }
   }

   private static DataObject getRoleDataObject(Criteria roleCriteia) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSComponentRoles"));
      selectQuery.addJoin(new Join("ADSComponentRoles", "ADSComponentRolesVsProducts", new String[]{"COMPONENT_ROLE_ID"}, new String[]{"COMPONENT_ROLE_ID"}, 1));
      selectQuery.setCriteria(roleCriteia);
      selectQuery.addSelectColumn(Column.getColumn("ADSComponentRoles", "*"));
      selectQuery.addSelectColumn(Column.getColumn("ADSComponentRolesVsProducts", "*"));
      return CommonUtil.getPersistence().get(selectQuery);
   }

   private static void checkandAddProductRoleMappingtoUserDO(DataObject userDataObject, DataObject existingDataObject, Long roleID, Long productId) throws DataAccessException {
      Criteria roleCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "COMPONENT_ROLE_ID"), roleID, 0);
      Criteria productCriteria = new Criteria(Column.getColumn("ADSComponentRolesVsProducts", "PRODUCT_ID"), productId, 0);
      Row roleVsProductRow = existingDataObject.getRow("ADSComponentRolesVsProducts", DBUtil.andCriteria(productCriteria, roleCriteria));
      if (roleVsProductRow == null) {
         logger.log(Level.INFO, "CTM : Role Sync did not happen - adding product role mapping {0}", productId);
         Row rolesVsProductsRow = new Row("ADSComponentRolesVsProducts");
         rolesVsProductsRow.set("COMPONENT_ROLE_ID", roleID);
         rolesVsProductsRow.set("PRODUCT_ID", productId);
         userDataObject.addRow(rolesVsProductsRow);
      }
   }

   private static void checkandAddProductDelegationMappingtoUserDO(DataObject userDataObject, DataObject existingDataObject, Long delegationID, Long productId) throws DataAccessException {
      Criteria delegationCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegationVsProducts", "DELEGATION_ID"), delegationID, 0);
      Criteria productCriteria = new Criteria(Column.getColumn("ADSTechnicianDelegationVsProducts", "PRODUCT_ID"), productId, 0);
      Row delegationVsProductRow = existingDataObject.getRow("ADSTechnicianDelegationVsProducts", DBUtil.andCriteria(delegationCriteria, productCriteria));
      if (delegationVsProductRow == null) {
         logger.log(Level.INFO, "CTM : Delegation Sync did not happen - adding delegation sync ");
         delegationVsProductRow = new Row("ADSTechnicianDelegationVsProducts");
         delegationVsProductRow.set("DELEGATION_ID", delegationID);
         delegationVsProductRow.set("PRODUCT_ID", productId);
         userDataObject.addRow(delegationVsProductRow);
      }
   }

   private static Object addRolesandMappingtoUserDataObject(DataObject userDataObject, String roleName, Long productId, Object productUserId) throws DataAccessException {
      Row technicianRolesRow = new Row("ADSComponentRoles");
      technicianRolesRow.set("COMPONENT_ROLE_NAME", roleName);
      userDataObject.addRow(technicianRolesRow);
      Row rolesVsProductsRow = new Row("ADSComponentRolesVsProducts");
      rolesVsProductsRow.set("COMPONENT_ROLE_ID", technicianRolesRow.get("COMPONENT_ROLE_ID"));
      rolesVsProductsRow.set("PRODUCT_ID", productId);
      userDataObject.addRow(rolesVsProductsRow);
      Row technicianVsRolestRow = new Row("ADSTechnicianVsComponentRoles");
      technicianVsRolestRow.set("TECHNICIAN_ID", productUserId);
      technicianVsRolestRow.set("COMPONENT_ROLE_ID", technicianRolesRow.get("COMPONENT_ROLE_ID"));
      userDataObject.addRow(technicianVsRolestRow);
      return technicianRolesRow.get("COMPONENT_ROLE_ID");
   }

   private static Object addDelegationandMappingtoUserDataObject(
      DataObject userDataObject, String delegationName, Long delegationTypeId, Long productId, Object productUserId
   ) throws DataAccessException {
      Row delegationRow = new Row("ADSTechnicianDelegations");
      delegationRow.set("DELEGATION_TYPE_ID", delegationTypeId);
      delegationRow.set("DELEGATION_ENTRY", delegationName);
      userDataObject.addRow(delegationRow);
      Row delegationVsProductRow = new Row("ADSTechnicianDelegationVsProducts");
      delegationVsProductRow.set("DELEGATION_ID", delegationRow.get("DELEGATION_ID"));
      delegationVsProductRow.set("PRODUCT_ID", productId);
      userDataObject.addRow(delegationVsProductRow);
      Row technicianVsDelegationRow = new Row("ADSTechnicianVsDelegations");
      technicianVsDelegationRow.set("TECHNICIAN_ID", productUserId);
      technicianVsDelegationRow.set("DELEGATION_ID", delegationRow.get("DELEGATION_ID"));
      userDataObject.addRow(technicianVsDelegationRow);
      return technicianVsDelegationRow.get("TECHNICIAN_VS_DELEGATION_ID");
   }

   public static HashMap<Long, HashMap<String, HashMap>> getDelegationSyncModuleDetails() throws Exception {
      if (delegationSyncModuleDetails == null || delegationSyncModuleDetails.size() == 0) {
         delegationSyncModuleDetails = new HashMap<>();
         new HashMap();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSDelegationSyncModules"));
         query.addJoin(
            new Join("ADSDelegationSyncModules", "ADSDelegationTypeVsProducts", new String[]{"DELEGTYPE_VS_PRODUCT_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1)
         );
         query.addJoin(new Join("ADSDelegationTypeVsProducts", "ADSDelegationTypes", new String[]{"DELEGATION_TYPE_ID"}, new String[]{"DELEGATION_TYPE_ID"}, 1));
         query.addSelectColumn(new Column(null, "*"));
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         Iterator iterator = dataObject.getRows("ADSDelegationSyncModules");

         while (iterator.hasNext()) {
            Row delegationSyncRow = (Row)iterator.next();
            Row delegationTypeRow = dataObject.getRow(
               "ADSDelegationTypes",
               new Criteria(Column.getColumn("ADSDelegationTypeVsProducts", "DELEGTYPE_VS_PRODUCT_ID"), delegationSyncRow.get("DELEGTYPE_VS_PRODUCT_ID"), 0)
            );
            HashMap hashMap = new HashMap();
            hashMap.put("COLUMN_NAME", delegationSyncRow.get("SYNC_COLUMN_NAME"));
            hashMap.put("DELEGATION_TYPE", delegationTypeRow.get("DELEGATION_TYPE"));
            Iterator productIterator = dataObject.getRows(
               "ADSDelegationTypeVsProducts",
               new Criteria(Column.getColumn("ADSDelegationTypeVsProducts", "DELEGTYPE_VS_PRODUCT_ID"), delegationSyncRow.get("DELEGTYPE_VS_PRODUCT_ID"), 0)
            );

            while (productIterator.hasNext()) {
               Row delegationTypeVsProductRow = (Row)productIterator.next();
               Long productId = (Long)delegationTypeVsProductRow.get("PRODUCT_ID");
               HashMap productSyncDetailsMap = delegationSyncModuleDetails.get(productId);
               if (productSyncDetailsMap == null) {
                  productSyncDetailsMap = new HashMap();
                  delegationSyncModuleDetails.put(productId, productSyncDetailsMap);
               }

               productSyncDetailsMap.put(delegationSyncRow.get("MODULE_NAME"), hashMap);
            }
         }
      }

      return delegationSyncModuleDetails;
   }
}
