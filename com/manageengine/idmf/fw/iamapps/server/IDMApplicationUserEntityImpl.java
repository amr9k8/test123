package com.manageengine.idmf.fw.iamapps.server;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMDefaultApplicationEntityImpl;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppModuleInterface;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMAppUser;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMConstants;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMHandler;
import com.manageengine.idmf.fw.user.IDMUserHandler;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMApplicationUserEntityImpl extends IDMDefaultApplicationEntityImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMApplicationUserEntityImpl.class.getName());
   private static IDMApplicationUserEntityImpl instance = null;

   public static IDMApplicationUserEntityImpl getInstance() {
      if (instance == null) {
         instance = new IDMApplicationUserEntityImpl();
      }

      return instance;
   }

   @Override
   public JSONObject getAssignedEntityDetails(Long configId, JSONObject requestData) throws Exception {
      ArrayList<Long> userIDS = IDMEntityMappedAppsHandler.getAssignedUserIDS(configId);
      Criteria defaultCriteria = new Criteria(Column.getColumn("IDMFUsers", "USER_ID"), userIDS.toArray(), 8);
      return IDMUserHandler.getAssignedUnassignedEntityDetails(requestData, defaultCriteria);
   }

   @Override
   public JSONObject getUnassignedEntityDetails(Long configId, JSONObject requestData) throws Exception {
      ArrayList<Long> userIDS = IDMEntityMappedAppsHandler.getAssignedUserIDS(configId);
      Criteria defaultCriteria = new Criteria(Column.getColumn("IDMFUsers", "USER_ID"), userIDS.toArray(), 9);
      return IDMUserHandler.getAssignedUnassignedEntityDetails(requestData, defaultCriteria);
   }

   @Override
   public JSONObject getAllEntityDetails(JSONObject requestData) throws Exception {
      try {
         return IDMUserHandler.getAssignedUnassignedEntityDetails(requestData, null);
      } catch (Exception var3) {
         return null;
      }
   }

   @Override
   public boolean assignEntityDetails(Long configID, JSONObject requestData) {
      try {
         new JSONArray();
         JSONArray e;
         if (requestData.has("SELECTED_ENTITIES")) {
            e = requestData.getJSONObject("SELECTED_ENTITIES").getJSONArray("User");
         } else {
            e = requestData.getJSONArray("SELECTED_ENTITY_IDS");
         }

         e = IDMEntityMappedAppsHandler.removeExistingUsersFromList(configID, e);
         DataObject assignmentDObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (int i = 0; i < e.length(); i++) {
            long userID = e.getLong(i);
            if (userID > 0L) {
               Row r = new Row("IDMFAppUserConfig");
               r.set("USER_ID", userID);
               r.set("APP_CONFIG_ID", configID);
               r.set("ASSIGNED_BY", IDMCommonUtil.getCurrentUser().getDisplayName());
               r.set("ASSIGNED_TIME", System.currentTimeMillis());
               assignmentDObj.addRow(r);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).add(assignmentDObj);
         return true;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error occured while assigning user details" + var9.getMessage(), (Throwable)var9);
         return false;
      }
   }

   @Override
   public boolean unassignEntityDetails(Long configId, JSONObject requestData) {
      try {
         new JSONArray();
         JSONArray e;
         if (requestData.has("SELECTED_ENTITIES")) {
            e = requestData.getJSONObject("SELECTED_ENTITIES").getJSONArray("User");
         } else {
            e = requestData.getJSONArray("SELECTED_ENTITY_IDS");
         }

         Object[] selUsersArr = JSONUtil.getObjectArray(e);
         Criteria delCrit = new Criteria(Column.getColumn("IDMFAppUserConfig", "APP_CONFIG_ID"), configId, 0, false);
         delCrit = delCrit.and(new Criteria(Column.getColumn("IDMFAppUserConfig", "USER_ID"), selUsersArr, 8, false));
         CommonUtil.getPersistence(new boolean[0]).delete(delCrit);
         return true;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occured while assigning user details" + var6.getMessage(), (Throwable)var6);
         return false;
      }
   }

   @Override
   public int getAssignedEntityCount(Long configID) {
      int count = 0;

      try {
         DataObject applicationAssignmentDObj = DBUtil.getDataObject("IDMFAppUserConfig", "APP_CONFIG_ID", configID);
         int rowCount = applicationAssignmentDObj.size("IDMFAppUserConfig");
         count = rowCount > 0 ? rowCount : 0;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred while assigned users count" + var5.getMessage(), (Throwable)var5);
      }

      return count;
   }

   @Override
   public boolean deleteEntityDetail(Long configId) {
      try {
         Criteria deleteCrit = new Criteria(Column.getColumn("IDMFAppUserConfig", "APP_CONFIG_ID"), configId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(deleteCrit);
         return true;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred while deleting user from application :: " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   @Override
   public ArrayList getMappedAppConfigIds(Long userID) {
      ArrayList<Long> configIDS = new ArrayList<>();

      try {
         DataObject appUserConfigDO = DBUtil.getDataObject("IDMFAppUserConfig", "USER_ID", userID);
         Iterator<Row> appUserConfigItr = appUserConfigDO.getRows("IDMFAppUserConfig");

         while (appUserConfigItr.hasNext()) {
            Row appUserConfigRow = appUserConfigItr.next();
            long appConfigID = (Long)appUserConfigRow.get("APP_CONFIG_ID");
            DataObject configParamDObj = DBUtil.getDataObject("IDMFAppConfigParams", "APP_CONFIG_ID", appConfigID);
            Row moduleRow = configParamDObj.getRow("IDMFAppConfigParams", new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), "MODULES", 0));
            if (moduleRow != null) {
               JSONObject modules = IDMAppHandler.getModulesBit();
               Long enabledModules = Long.valueOf((String)moduleRow.get("PARAM_VALUE"));
               Iterator<String> moduleKeys = modules.keys();

               while (moduleKeys.hasNext()) {
                  String key = moduleKeys.next();
                  if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
                     IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
                     boolean isUserAccessible = idmAppModuleInterface.isAppAllowedForUserAccess(appConfigID);
                     if (isUserAccessible) {
                        configIDS.add(appConfigID);
                     }
                  }
               }
            }
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting app_config_id count :: " + var16.getMessage(), (Throwable)var16);
      }

      return configIDS;
   }

   @Override
   public void setAdditionalAppAttributes(Long configID, JSONObject appConfigProps) {
      try {
         Row appConfigRow = (Row)DBUtil.getRowFromTable("IDMFAppConfig", "APP_CONFIG_ID", configID);
         appConfigProps.put("IS_ENABLED", appConfigRow.get("IS_ENABLED"));
         Row accessAudit = (Row)DBUtil.getRowFromTable("IDMFAppAccessAudit", "APP_CONFIG_ID", configID);
         if (accessAudit == null) {
            appConfigProps.put("IS_NEW_APP", true);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred while setting custom app_config props :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   @Override
   public void handleUserProvisioning(Long configID, JSONArray userIDS, Long scimOperation, JSONArray errorsArray) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         Long enabledModules = Long.parseLong(IDMAppHandler.getAppConfigParams(configID, "MODULES"));
         JSONObject scimDetails = IDMAppHandler.getConfigProps(configID);
         Boolean isEnabled = Boolean.parseBoolean(scimDetails.optString("IS_SCIM_ENABLED", "false"));
         Boolean isVerified = Boolean.parseBoolean(scimDetails.optString("IS_SCIM_VERIFIED", "false"));
         if (!isEnabled || !isVerified) {
            return;
         }

         for (int i = 0; i < userIDS.length(); i++) {
            long userID = userIDS.getLong(i);
            DataObject userDO = persistence.get("IDMFUsers", new Criteria(Column.getColumn("IDMFUsers", "USER_ID"), userID, 0));
            if (userDO.containsTable("IDMFUsers")) {
               Row userRow = userDO.getFirstRow("IDMFUsers");
               JSONObject directorTypeDetails = IDMDirectoryHandler.getDirectoryTypeForDirectory((Long)userRow.get("DIRECTORY_ID"));
               Long directoryTypeId = directorTypeDetails.getJSONObject("attributes").getLong("DIRECTORY_TYPE_ID");
               Criteria scimCriteria = new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "APP_CONFIG_ID"), configID, 0);
               scimCriteria = scimCriteria.and(new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "DIRECTORY_TYPE_ID"), directoryTypeId, 0));
               DataObject scimDO = persistence.get("IDMFUserProvisioningMapping", scimCriteria);
               if (scimDO.containsTable("IDMFUserProvisioningMapping")) {
                  boolean result = false;
                  Row scimRow = scimDO.getFirstRow("IDMFUserProvisioningMapping");
                  JSONObject userProps = fillUserProvisioningProps(userRow, directoryTypeId, configID);
                  if (scimOperation == IDMSCIMHandler.SCIM_OPERATION.CREATE_USER && (Boolean)scimRow.get("IS_CREATE_ENABLED")) {
                     IDMSCIMAppUser provisionedUser = IDMSCIMHandler.handleCreateUser(configID, scimDetails, userProps);
                     result = !provisionedUser.getProvisioningStatus().equals(IDMSCIMConstants.ProvisioningStatus.FAILURE);
                     if (!result) {
                        errorsArray.put(JSONAPIUtil.getErrorObject(userRow.get("LOGIN_NAME").toString(), rb.getString("Unable to create user in application.")));
                     }
                  } else if (scimOperation == IDMSCIMHandler.SCIM_OPERATION.CREATE_USER && enabledModules.equals(IDMAppHandler.SCIM_MODULE_FLAG)) {
                     errorsArray.put(JSONAPIUtil.getErrorObject((String)userRow.get("LOGIN_NAME"), "idmf.applications.assignment.scim.create_not_enabled.text"));
                  }

                  if (scimOperation == IDMSCIMHandler.SCIM_OPERATION.DELETE_USER && (Boolean)scimRow.get("IS_DELETE_ENABLED")) {
                     result = IDMSCIMHandler.handleDeleteUser(scimDetails, userProps);
                     if (!result) {
                        errorsArray.put(JSONAPIUtil.getErrorObject(userRow.get("LOGIN_NAME").toString(), "Unable to delete user in application."));
                     }
                  } else if (scimOperation == IDMSCIMHandler.SCIM_OPERATION.DELETE_USER && enabledModules.equals(IDMAppHandler.SCIM_MODULE_FLAG)) {
                     errorsArray.put(JSONAPIUtil.getErrorObject((String)userRow.get("LOGIN_NAME"), "idmf.applications.assignment.scim.delete_not_enabled.text"));
                  }

                  if (!result && enabledModules.equals(IDMAppHandler.SCIM_MODULE_FLAG)) {
                     userIDS.put(i, -1);
                  }
               }
            }
         }
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "Error occurred while assigning user details" + var24.getMessage(), (Throwable)var24);
      }
   }

   @Override
   public Boolean isAppAssignedForEntity(JSONObject userObject, Long appConfigId) {
      try {
         Long loginId = userObject.optLong("LOGIN_ID");
         Criteria crit = new Criteria(Column.getColumn("IDMFAppUserConfig", "USER_ID"), loginId, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFAppUserConfig", "APP_CONFIG_ID"), appConfigId, 0));
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppUserConfig", crit);
         return !dO.isEmpty();
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occured while checking user app permission " + var6.getMessage(), (Throwable)var6);
         return false;
      }
   }

   public static JSONObject fillUserProvisioningProps(Row userRow, Long dirTypeId, Long appConfigId) {
      JSONObject userProps = new JSONObject();

      try {
         JSONObject userValues = new JSONObject();
         userValues.put("DIRECTORY_ID", userRow.get("DIRECTORY_ID"));
         userValues.put("LOGIN_NAME", userRow.get("LOGIN_NAME"));
         userValues.put("DIRECTORY_TYPE_ID", dirTypeId);
         IDMSCIMHandler.fillSCIMUserProvisioning(appConfigId, userValues, userProps);
         userProps.put("USER_ID", userRow.get("USER_ID"));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in fillUserProvisioningProps method" + var5.getMessage(), (Throwable)var5);
      }

      return userProps;
   }
}
