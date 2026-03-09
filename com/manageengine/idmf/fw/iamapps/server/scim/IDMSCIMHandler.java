package com.manageengine.idmf.fw.iamapps.server.scim;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.idmf.fw.directory.IDMDirectory;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMSCIMHandler {
   private static final Logger LOGGER = Logger.getLogger(IDMSCIMHandler.class.getName());
   public static final String[] SCIM_PROPERTIES = new String[]{"SCIM_API_URL", "SCIM_VERSION", "SUPPORTED_SCIM_OPERATIONS_BIT", "AUTH_METHOD_TYPE"};
   public static final String[] SCIM_CONFIG_PARAMS = new String[]{
      "SCIM_API_URL",
      "SCIM_API_KEY",
      "SCIM_VERSION",
      "SUPPORTED_SCIM_OPERATIONS_BIT",
      "AUTH_METHOD_TYPE",
      "IS_SCIM_ENABLED",
      "IS_SCIM_VERIFIED",
      "IS_CREATE_USER",
      "IS_DELETE_USER"
   };
   public static final ArrayList<String> SCIM_BOOL_PRPOPERTIES = new ArrayList<>(
      Arrays.asList("IS_SCIM_ENABLED", "IS_SCIM_VERIFIED", "IS_CREATE_USER", "IS_DELETE_USER")
   );
   public static final ArrayList<Integer> HTTP_INVALID_HOST_STATUS_CODES = new ArrayList<>(Arrays.asList(400, 404, 403, 500));
   public static final ArrayList<Integer> HTTP_INVALID_AUTH_STATUS_CODES = new ArrayList<>(Arrays.asList(401));

   public static void fillSCIMDefaultProps(Long appId, JSONObject formData) {
      String[] defaultPropsList = IDMSCIMConstants.SCIM_DEFAULT_REPLACEABLE_PROPS;

      try {
         JSONObject scimProps = getSCIMProps(appId);

         for (String s : defaultPropsList) {
            if (!scimProps.isNull("DEFAULT_" + s)) {
               formData.put(s, replaceIdentifiersForSCIM(String.valueOf(scimProps.get("DEFAULT_" + s)), formData));
               formData.put(s + "_FIELD_FOR", 4);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while filling default SCIM properties :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static String replaceIdentifiersForSCIM(String val, JSONObject formData) {
      String[] identifiersList = new String[]{
         "DOMAIN_NAME", "SAML_IDENTIFIER_1", "SAML_IDENTIFIER_2", "AUTH_IDENTIFIER_1", "AUTH_IDENTIFIER_2", "AUTH_IDENTIFIER_3"
      };

      try {
         for (int i = 0; i < identifiersList.length; i++) {
            String replaceText = "%" + identifiersList[i] + "%";
            if (val.contains(replaceText)) {
               val = val.replaceAll(replaceText, formData.optString(identifiersList[i], null));
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return val;
   }

   public static void flushMappedUserProvisioningDetails(Long appConfigId, Long dirId) {
      Criteria c = null;

      try {
         c = new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "APP_CONFIG_ID"), appConfigId, 0);
         c = c.and(new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "DIRECTORY_TYPE_ID"), dirId, 0));
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Wrong application ID Exception :: ", (Throwable)var4);
      }
   }

   public static JSONObject getUserProvisioningMappingDetails(Long appId, Long appConfigId, Long dirTypeId) {
      try {
         if (appConfigId != -1L) {
            Criteria crit = new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "APP_CONFIG_ID"), appConfigId, 0);
            crit = crit.and(new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "DIRECTORY_TYPE_ID"), dirTypeId, 0));
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFUserProvisioningMapping", crit);
            if (dataObject.containsTable("IDMFUserProvisioningMapping")) {
               return JSONUtil.getTableFirstRowAsJSON(dataObject, "IDMFUserProvisioningMapping");
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while creating SCIM User " + var5.getMessage(), (Throwable)var5);
      }

      return null;
   }

   public static void setUserProvisioningMappingDetails(JSONObject userProvisionDetails) {
      try {
         Criteria userProvCriteria = new Criteria(
            Column.getColumn("IDMFUserProvisioningMapping", "APP_CONFIG_ID"), userProvisionDetails.getLong("APP_CONFIG_ID"), 0
         );
         userProvCriteria = userProvCriteria.and(
            new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "DIRECTORY_TYPE_ID"), userProvisionDetails.getLong("DIRECTORY_TYPE_ID"), 0)
         );
         DataObject userProvDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFUserProvisioningMapping", userProvCriteria);
         Row userProvRow = userProvDO.containsTable("IDMFUserProvisioningMapping")
            ? userProvDO.getFirstRow("IDMFUserProvisioningMapping")
            : new Row("IDMFUserProvisioningMapping");
         Iterator<String> keys = userProvisionDetails.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            userProvRow.set(key, userProvisionDetails.get(key));
         }

         if (userProvDO.containsTable("IDMFUserProvisioningMapping")) {
            userProvDO.updateRow(userProvRow);
            CommonUtil.getPersistence(new boolean[0]).update(userProvDO);
         } else {
            userProvDO.addRow(userProvRow);
            CommonUtil.getPersistence(new boolean[0]).add(userProvDO);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error while creating SCIM User :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static IDMSCIMAppUser handleCreateUser(Long appConfigId, JSONObject scimDetails, JSONObject userProps) {
      try {
         if (!userProps.has("ACTIVE")) {
            userProps.put("ACTIVE", true);
         }

         IDMSCIMAppUser idmscimAppUser = IDMSCIMUtils.createUser(scimDetails, userProps);
         if (idmscimAppUser.getProvisioningStatus() == IDMSCIMConstants.ProvisioningStatus.SUCCESS
            || idmscimAppUser.getProvisioningStatus() == IDMSCIMConstants.ProvisioningStatus.USER_EXISTS) {
            addUserProvisioningStatus(appConfigId, userProps, idmscimAppUser);
         }

         return idmscimAppUser;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while creating SCIM Users " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static boolean handleDeleteUser(JSONObject scimDetails, JSONObject userProps) {
      try {
         return IDMSCIMUtils.deleteUser(scimDetails, userProps);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while deleting SCIM Users " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static Boolean isSCIMPropsUpdated(JSONObject attributes, JSONObject oldAttributes) {
      Boolean isSCIMPropsUpdated = false;

      try {
         Boolean isSCIMEnabled = attributes.optBoolean("IS_SCIM_ENABLED", oldAttributes.optBoolean("IS_SCIM_ENABLED"));
         isSCIMPropsUpdated = isSCIMEnabled
            && (
               attributes.has("SCIM_API_KEY")
                  || attributes.has("SCIM_IDENTIFIER")
                  || attributes.has("DOMAIN_IDENTIFIER")
                  || attributes.has("CUSTOM_IDENTIFIER")
            );
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while checking scim properties updated or not :: " + var4.getMessage(), (Throwable)var4);
      }

      return isSCIMPropsUpdated;
   }

   public static JSONObject getSCIMProps(Long appId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFSCIMProps", "APP_ID"), appId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFSCIMProps", crit);
         if (dataObj.containsTable("IDMFSCIMProps")) {
            return JSONUtil.getTableFirstRowAsJSON(dataObj, "IDMFSCIMProps");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var3);
      }

      return null;
   }

   public static Row getUserProvisioningMapping(Long appConfigId, Long dirTypeId) {
      Row scimRow = null;

      try {
         Criteria scimCriteria = new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "APP_CONFIG_ID"), appConfigId, 0);
         scimCriteria = scimCriteria.and(new Criteria(Column.getColumn("IDMFUserProvisioningMapping", "DIRECTORY_TYPE_ID"), dirTypeId, 0));
         scimRow = DBUtil.getRowFromTable("IDMFUserProvisioningMapping", scimCriteria);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while getting users provisioning row: ", (Throwable)var4);
      }

      return scimRow;
   }

   public static void fillSCIMUserProvisioning(Long appConfigId, JSONObject userValues, JSONObject userProps) {
      try {
         Long directoryTypeId = userValues.getLong("DIRECTORY_TYPE_ID");
         if (getUserProvisioningMapping(appConfigId, directoryTypeId) != null) {
            IDMDirectory directoryImpl = IDMDirectoryUtils.getDirectoryImplClassForDirectoryTypeId(directoryTypeId);
            directoryImpl.fillSCIMUserProps(userProps, userValues.get("LOGIN_NAME").toString(), (Long)userValues.get("DIRECTORY_ID"));
            Long loginId = userValues.has("LOGIN_ID") ? userValues.optLong("LOGIN_ID") : null;
            String logonName = userProps.has("LOGON_NAME") ? userProps.optString("LOGON_NAME") : userProps.getString("EMAIL");
            String mappedUserName = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, loginId, directoryTypeId, logonName, false);
            userProps.put("USER_NAME", mappedUserName);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error while getting users scim user provisioning: ", (Throwable)var8);
      }
   }

   public static boolean isSuccess(Integer statusCode) {
      return statusCode >= 200 && statusCode < 300;
   }

   public static void addUserProvisioningStatus(Long appConfigId, JSONObject userProps, IDMSCIMAppUser idmscimAppUser) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("APFAppProvisionedUsers");
         row.set("APP_CONFIG_ID", appConfigId);
         row.set("USER_ID", userProps.optLong("USER_ID"));
         row.set("USER_EXTERNAL_APP_ID", idmscimAppUser.getUserAppExternalId());
         row.set("TARGET_USERNAME", userProps.optString("USER_NAME"));
         row.set("STATUS", idmscimAppUser.getProvisioningRemarks());
         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while addUserProvisioningStatus: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static boolean isUserProvisionedForApp(Long appConfigId, Long userId) {
      try {
         Criteria configIdCriteria = new Criteria(Column.getColumn("APFAppProvisionedUsers", "APP_CONFIG_ID"), appConfigId, 0);
         Criteria userIdCriteria = configIdCriteria.and(new Criteria(Column.getColumn("APFAppProvisionedUsers", "USER_ID"), userId, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("APFAppProvisionedUsers", userIdCriteria);
         if (!dataObject.isEmpty()) {
            LOGGER.log(Level.INFO, "User already provisioned for this target application, User Id - " + userId);
            return true;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error in isUserProvisionedForApp: " + var5.getMessage(), (Throwable)var5);
      }

      return false;
   }

   public static long getProvisionedUsersCount(Long appConfigId) {
      try {
         Criteria configIdCriteria = new Criteria(Column.getColumn("APFAppProvisionedUsers", "APP_CONFIG_ID"), appConfigId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("APFAppProvisionedUsers", configIdCriteria);
         if (dataObject.size("APFAppProvisionedUsers") != -1) {
            return Long.valueOf((long)dataObject.size("APFAppProvisionedUsers"));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error in getProvisionedUsersCount: " + var3.getMessage(), (Throwable)var3);
      }

      return 0L;
   }

   public static ArrayList getProvisionedConfigIdsForUser(Long userId) {
      ArrayList<Long> appConfigIds = new ArrayList<>();

      try {
         DataObject dataObject = DBUtil.getDataObject("APFAppProvisionedUsers", "USER_ID", userId, 0);
         if (!dataObject.isEmpty()) {
            Iterator<Row> iterator = dataObject.getRows("APFAppProvisionedUsers");

            while (iterator.hasNext()) {
               Row row = iterator.next();
               appConfigIds.add((Long)row.get("APP_CONFIG_ID"));
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error in getProvisionedConfigIdsForUser: " + var5.getMessage(), (Throwable)var5);
      }

      return appConfigIds;
   }

   public static class SCIMUser {
      public static final String ID = "ID";
      public static final String EMAIL = "EMAIL";
      public static final String USER_NAME = "USER_NAME";
      public static final String FIRST_NAME = "FIRST_NAME";
      public static final String LAST_NAME = "LAST_NAME";
      public static final String LOGON_NAME = "LOGON_NAME";
      public static final String ACTIVE = "ACTIVE";
      public static final String EXTERNAL_ID = "EXTERNAL_ID";
   }

   public static class SCIM_OPERATION {
      public static final Long CREATE_USER = 1L;
      public static final Long DELETE_USER = 8L;
      public static final Long UPDATE_USER = 2L;
   }
}
