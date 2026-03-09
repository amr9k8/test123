package com.manageengine.idmf.fw.directory;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationHandler;
import com.manageengine.idmf.fw.authentication.IDMAuthenticationUtil;
import com.manageengine.idmf.fw.scheduler.IDMSchedulerHandler;
import com.manageengine.idmf.fw.user.IDMManageUserHandler;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class IDMAbstractDirectoryImpl implements IDMDirectory {
   public static Logger logger = Logger.getLogger(IDMAbstractDirectoryImpl.class.getName());

   public JSONObject preAdd(JSONObject data) {
      return null;
   }

   public JSONObject preUpdate(JSONObject data) {
      return null;
   }

   public String getDirectoryName(JSONObject data) {
      return null;
   }

   @Override
   public JSONObject addDirectory(JSONObject data) {
      JSONObject response = new JSONObject();

      try {
         JSONObject preAdd = this.preAdd(data);
         boolean canAddDirectory = preAdd == null || !preAdd.has("errors") || preAdd.getJSONArray("errors").length() <= 0;
         if (canAddDirectory) {
            String directoryName = this.getDirectoryName(data);
            JSONObject relationships = data.getJSONObject("relationships");
            JSONObject directoryDetails = new JSONObject();
            directoryDetails.put("DIRECTORY_NAME", directoryName);
            directoryDetails.put("DIRECTORY_TYPE_ID", relationships.getJSONObject("directory-type").getJSONObject("data").getLong("id"));
            JSONObject attributes = data.getJSONObject("attributes");
            attributes.put("DIRECTORY_NAME", directoryName);
            attributes.put("DIRECTORY_TYPE_ID", directoryDetails.getLong("DIRECTORY_TYPE_ID"));
            JSONObject directoryParams = this.getDirectoryParams(data, directoryDetails);
            directoryDetails.put("directory-params", directoryParams);
            response = IDMDirectoryHandler.addDirectory(directoryDetails);
            if (response != null) {
               JSONObject addResponse = response.getJSONObject("data");
               this.postAdd(addResponse);
               IDMDirectoryHandler.getLastDirectorySyncDetails(addResponse.getLong("id"), addResponse.getJSONObject("attributes"));
               IDMAuthenticationUtil.syncDirectoryToIDMA(addResponse.getLong("id"), directoryName, directoryParams.getString("DIRECTORY_PROVIDER"), true);
            }
         } else {
            response.put("errors", preAdd.getJSONArray("errors"));
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception occurred while adding a directory :: " + var11.getMessage(), (Throwable)var11);
      }

      return response;
   }

   @Override
   public JSONObject updateDirectory(JSONObject data) {
      JSONObject response = new JSONObject();

      try {
         JSONObject preUpdate = this.preUpdate(data);
         JSONObject attributes = data.getJSONObject("attributes");
         boolean canUpdateDirectory = preUpdate == null || !preUpdate.has("errors") || preUpdate.getJSONArray("errors").length() <= 0;
         if (canUpdateDirectory) {
            if (preUpdate != null && preUpdate.getJSONObject("attributes").has("DOMAIN_NAME")) {
               attributes.put("DOMAIN_NAME", preUpdate.getJSONObject("attributes").get("DOMAIN_NAME"));
            }

            Long directoryId = data.getLong("id");
            if (attributes.has("DAILY_SYNC_TIME_HOUR") || attributes.has("DAILY_SYNC_TIME_MIN")) {
               IDMDirectoryHandler.updateScheduler(
                  directoryId, attributes.optString("DAILY_SYNC_TIME_HOUR", null), attributes.optString("DAILY_SYNC_TIME_MIN", null)
               );
               response.put("data", this.getDirectoryDetails(directoryId));
            }

            JSONObject oldAttributes = data.getJSONObject("oldAttributes");
            if (!attributes.has("DIRECTORY_NAME")) {
               attributes.put("DIRECTORY_NAME", IDMDirectoryHandler.getDirectoryName(directoryId));
            }

            String directoryName = attributes.getString("DIRECTORY_NAME");
            IDMDirectoryHandler.updateDirectory(directoryId, data);
            data.remove("oldAttributes");
            response = this.getDirectoryDetails(directoryId);
            this.postUpdate(response.getJSONObject("data"));
            JSONObject authInfo = IDMAuthenticationHandler.getIDMSAMLConfiguration();
            if (authInfo != null) {
               IDMAuthenticationUtil.syncDirectoryToIDMA(directoryId, directoryName, oldAttributes.optString("DIRECTORY_PROVIDER"), true);
            }
         } else {
            response.put("errors", preUpdate.getJSONArray("errors"));
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var10);
      }

      return response;
   }

   public JSONObject getDirectoryParams(JSONObject data, JSONObject directoryDetails) {
      return null;
   }

   public void postAdd(JSONObject data) {
      logger.log(Level.INFO, " Directory Added Successfully :: {0} ", data);

      try {
         JSONObject relationships = data.getJSONObject("relationships");
         JSONObject directoryTypeInfo = relationships.getJSONObject("directory-type").getJSONObject("data");
         if (!directoryTypeInfo.has("attributes")) {
            directoryTypeInfo = IDMDirectoryHandler.getDirectoryTypeDetails(relationships.getJSONObject("directory-type").getJSONObject("data").getLong("id"));
         }

         JSONObject typeAttrs = directoryTypeInfo.getJSONObject("attributes");
         String syncClass = typeAttrs.getString("SYNC_CLASS");
         JSONObject schedulerConfig = new JSONObject();
         schedulerConfig.put("SCHEDULER_CLASS_NAME", syncClass).put("SCHEDULER_TYPE", IDMSchedulerHandler.SCHEDULER_TYPE.DAILY.getSchedulerTypeId());
         schedulerConfig.put("SCHEDULER_NAME", "Directory Scheduler - " + data.getLong("id"));
         schedulerConfig.put("HOURS", 0).put("MINUTES", 0);
         schedulerConfig.put("SCHEDULE_FREQUENCY", "DAILY");
         schedulerConfig.put("START_INSTANTLY", true);
         IDMDirectoryHandler.addScheduler(data.getLong("id"), schedulerConfig);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }
   }

   public void postUpdate(JSONObject data) {
      logger.log(Level.INFO, " Directory Updated Successfully :: {0} ", data);
   }

   @Override
   public JSONObject getDirectoryDetails(Long directoryID) {
      JSONObject resp = new JSONObject();
      JSONArray included = null;
      String TYPE = IDMResources.ResourceType.DIRECTORY.getResType();
      JSONObject directory = null;

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFDirectories");
         tablesList.add("IDMFDirectoryParams");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria directoryCriteria = new Criteria(new Column("IDMFDirectories", "DIRECTORY_ID"), directoryID, 0);
         directoryCriteria = directoryCriteria.and(new Criteria(Column.getColumn("IDMFDirectoryParams", "PARAM_NAME"), IDMDirectoryHandler.DIRECTORY_PARAMS, 8));
         SelectQuery directoryQuery = QueryConstructor.get(tablesList, isLeftJoins, directoryCriteria);
         DataObject directoryDO = CommonUtil.getPersistence(new boolean[0]).get(directoryQuery);
         if (directoryDO.containsTable("IDMFDirectories")) {
            directory = new JSONObject();
            JSONObject directoryAttrs = DBUtil.getRowAsJSON(directoryDO.getFirstRow("IDMFDirectories"));
            Iterator<Row> paramItr = directoryDO.getRows("IDMFDirectoryParams");

            while (paramItr.hasNext()) {
               Row paramRow = paramItr.next();
               directoryAttrs.put((String)paramRow.get("PARAM_NAME"), paramRow.get("PARAM_VALUE"));
            }

            JSONObject directorySchedulerConfig = IDMDirectoryHandler.getSchedulerConfig(directoryID);
            if (directorySchedulerConfig != null) {
               JSONObject directorySchedulerConfigAttrs = IDMSchedulerHandler.getSchedulerConfiguration(directorySchedulerConfig.getLong("SCHEDULER_CONFIG_ID"));
               directoryAttrs.put("DAILY_SYNC_TIME_HOUR", directorySchedulerConfigAttrs.get("TIME_OF_DAY"));
               directoryAttrs.put("DAILY_SYNC_TIME_MIN", directorySchedulerConfigAttrs.get("MIN_OF_HOUR"));
               directoryAttrs.put("DAILY_SYNC_TIME_SEC", directorySchedulerConfigAttrs.get("SEC_OF_MIN"));
               directoryAttrs.put("SYNC_SETUP", true);
               IDMDirectoryHandler.getLastDirectorySyncDetails(directoryID, directoryAttrs);
            } else {
               directoryAttrs.put("SYNC_SETUP", false);
            }

            JSONObject relationship = new JSONObject();
            included = new JSONArray();
            this.setAdditionalAttributes(directoryID, directoryAttrs, relationship, included);
            relationship.put(
               "directory-type",
               JSONAPIUtil.getResourceObject(JSONAPIUtil.getResourceObject("directory-types", directoryAttrs.get("DIRECTORY_TYPE_ID").toString()))
            );
            directory.put("id", directoryAttrs.get("DIRECTORY_ID"));
            directory.put("type", TYPE);
            directory.put("attributes", directoryAttrs);
            directory.put("relationships", relationship);
         }

         resp.put("data", directory);
         if (included != null) {
            resp.put("included", included);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Error while getting directory details :: " + var14.getMessage(), (Throwable)var14);
      }

      return resp;
   }

   public JSONObject preDelete(JSONObject data) throws Exception {
      JSONObject response = null;
      JSONArray errorsArr = new JSONArray();
      if (IDMDirectoryHandler.isSyncRunningForDirectory(data.getLong("id"))) {
         errorsArr.put(JSONAPIUtil.getErrorObject(I18N.getInstance().getBundle().getString("idmf.directory.error_msg.unable_to_delete_directory_sync_running")));
      }

      if (null != errorsArr && errorsArr.length() > 0) {
         response = new JSONObject();
         response.put("errors", errorsArr);
      }

      return response;
   }

   @Override
   public JSONObject deleteDirectory(JSONObject data) {
      JSONObject response = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject preDelete = this.preDelete(data);
         boolean canDeleteDirectory = preDelete == null || !preDelete.has("errors") || preDelete.getJSONArray("errors").length() <= 0;
         if (canDeleteDirectory) {
            DataObject dirDO = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFDirectories", "DIRECTORY_ID", data.getLong("id"));
            String tagName = IDMDirectoryHandler.getDirectoryTypeForDirectory(data.getLong("id")).getJSONObject("attributes").getString("TAG_NAME");
            IDMDirectoryHandler.deleteScheduler(data.getLong("id"));
            IDMDirectoryHandler.deleteDirectory(data.getLong("id"));
            JSONObject authInfo = IDMAuthenticationHandler.getIDMSAMLConfiguration();
            if (authInfo != null) {
               IDMAuthenticationUtil.syncDirectoryToIDMA(data.getLong("id"), null, tagName, false);
            }

            this.postDelete(data);
            long directoryTypeId = (Long)dirDO.getFirstRow("IDMFDirectories").get("DIRECTORY_TYPE_ID");
            String directoryTypeName = rb.getString(
               (String)((Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID", directoryTypeId))
                  .get("TYPE_DISPLAY_NAME")
            );
            response.put("remarks", new String[]{(String)dirDO.getFirstRow("IDMFDirectories").get("DIRECTORY_NAME"), directoryTypeName});
         } else {
            response.put("errors", preDelete.getJSONArray("errors"));
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      return response;
   }

   public void postDelete(JSONObject data) throws Exception {
      logger.log(Level.INFO, " Post Delete Called for Directory ID :: {0} ", data.getLong("id"));
   }

   @Override
   public void setAdditionalAttributes(Long directoryID, JSONObject attributes, JSONObject relationship, JSONArray included) {
   }

   @Override
   public void deletePreviousDirectorySyncData(Long directoryID) {
      try {
         DataObject usersDO = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFUsers", "DIRECTORY_ID", directoryID);
         Iterator userRows = usersDO.getRows("IDMFUsers");

         while (userRows.hasNext()) {
            Row userRow = (Row)userRows.next();
            JSONObject data = new JSONObject();
            data.put("id", userRow.get("USER_ID"));
            IDMManageUserHandler.deleteUser(data);
         }

         Criteria deleteUsersCriteria = new Criteria(Column.getColumn(this.getDirectoryTableName(), "DIRECTORY_ID"), directoryID, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(deleteUsersCriteria);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   @Override
   public JSONObject getAllUsers(String directoryTypeDisplayName, JSONObject request) {
      String TYPE = IDMResources.ResourceType.DIRECTORY_USER.getResType();
      Integer pageNumber = request.optInt("PAGE_NUMBER", 1);
      Integer pageSize = request.optInt("PAGE_SIZE", 25);
      String selectedUserStatus = request.optString("SELECTED_USER_STATUS", "ALL");
      JSONObject resp = new JSONObject();
      JSONObject meta = new JSONObject();
      JSONArray users = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         JSONArray search = request.has("search") ? new JSONArray(request.getString("search")) : null;
         JSONArray filter = request.has("filter") ? new JSONArray(request.getString("filter")) : null;
         SelectQuery query = this.getAllUsersSelectQuery(selectedUserStatus, search, filter);
         String uniqueColumnName = this.getUniqueColumnName();
         Range range = com.manageengine.ads.fw.common.db.DBUtil.constructRange(pageNumber, pageSize);
         int totalCount = (int)DBUtilHandler.getTotalCount(query);
         JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
         query.setRange(range);
         RelationalAPI relationalAPI = DBHandler.getRelationalAPI(new String[0]);
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject userAttributes = new JSONObject();
            JSONObject user = new JSONObject();
            int columnCount = dataSet.getColumnCount();

            for (int i = 1; i <= columnCount; i++) {
               String columnName = dataSet.getColumnName(i);
               Object columnValue = dataSet.getValue(i);
               userAttributes.put(columnName, columnValue);
               userAttributes.put("DIRECTORY_TYPE", directoryTypeDisplayName);
            }

            this.addUserAttrs(selectedUserStatus, userAttributes);
            user.put("id", userAttributes.getLong(uniqueColumnName));
            user.put("type", TYPE);
            user.put("attributes", userAttributes);
            users.put(user);
         }

         resp.put("data", users).put("meta", meta);
      } catch (Exception var28) {
         logger.log(Level.SEVERE, var28.getMessage(), (Throwable)var28);
      } finally {
         com.manageengine.ads.fw.common.db.DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return resp;
   }

   public SelectQuery getAllUsersSelectQuery(String status, JSONArray search, JSONArray filter) {
      return null;
   }

   public void addUserAttrs(String status, JSONObject userAttributes) {
   }

   @Override
   public JSONObject updateDirectoryUser(JSONObject data) {
      return null;
   }

   @Override
   public void handleSyncedUser(Long syncId, String email, String userName, Row userRow) {
   }

   @Override
   public JSONObject getUnmanagedUsers(JSONObject request) {
      String TYPE = IDMResources.ResourceType.LICENSED_USER.getResType();
      JSONObject resp = new JSONObject();
      JSONObject meta = new JSONObject();
      JSONArray users = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Integer pageNumber = request.optInt("PAGE_NUMBER", 1);
         Integer pageSize = request.optInt("PAGE_SIZE", 25);
         JSONArray search = request.has("search") ? new JSONArray(request.getString("search")) : null;
         Long directoryID = Long.parseLong(request.getString("DIRECTORY_ID"));
         SelectQuery query = this.getUnmanagedUsersQuery(directoryID, search);
         String uniqueColumnName = this.getUniqueColumnName();
         Range range = com.manageengine.ads.fw.common.db.DBUtil.constructRange(pageNumber, pageSize);
         int totalCount = (int)DBUtilHandler.getTotalCount(query);
         JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
         query.setRange(range);
         RelationalAPI relationalAPI = DBHandler.getRelationalAPI(new String[0]);
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject userAttributes = JSONUtil.datasetToJson(dataSet, new ADSResourceBundle[0]);
            JSONObject user = new JSONObject();
            user.put("id", userAttributes.getLong(uniqueColumnName));
            user.put("type", TYPE);
            user.put("attributes", userAttributes);
            users.put(user);
         }

         resp.put("data", users);
         resp.put("meta", meta);
      } catch (Exception var22) {
         logger.log(Level.SEVERE, var22.getMessage(), (Throwable)var22);
      } finally {
         com.manageengine.ads.fw.common.db.DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return resp;
   }

   public SelectQuery getUnmanagedUsersQuery(Long directoryID, JSONArray search) {
      return null;
   }

   @Override
   public JSONObject getManagedUnmanagedUsers(JSONObject request) {
      String TYPE = IDMResources.ResourceType.LICENSED_USER.getResType();
      JSONObject resp = new JSONObject();
      JSONObject meta = new JSONObject();
      JSONArray users = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Integer pageNumber = request.optInt("PAGE_NUMBER", 1);
         Integer pageSize = request.optInt("PAGE_SIZE", 25);
         Long directoryID = Long.parseLong(request.getString("DIRECTORY_ID"));
         JSONArray filter = request.getJSONArray("filter");
         SelectQuery query = this.getManagedUnmanagedUsersQuery(directoryID, filter);
         String uniqueColumnName = this.getUniqueColumnName();
         Range range = com.manageengine.ads.fw.common.db.DBUtil.constructRange(pageNumber, pageSize);
         int totalCount = (int)DBUtilHandler.getTotalCount(query);
         JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
         query.setRange(range);
         RelationalAPI relationalAPI = DBHandler.getRelationalAPI(new String[0]);
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject userAttributes = JSONUtil.datasetToJson(dataSet, new ADSResourceBundle[0]);
            JSONObject user = new JSONObject();
            user.put("id", userAttributes.getLong(uniqueColumnName));
            user.put("type", TYPE);
            user.put("attributes", userAttributes);
            users.put(user);
         }

         resp.put("data", users);
         resp.put("meta", meta);
      } catch (Exception var22) {
         logger.log(Level.SEVERE, var22.getMessage(), (Throwable)var22);
      } finally {
         com.manageengine.ads.fw.common.db.DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return resp;
   }

   public SelectQuery getManagedUnmanagedUsersQuery(Long directoryID, JSONArray filter) {
      return null;
   }

   @Override
   public void assignLicense(Long directoryID, Long scheduleID, JSONArray assignLicenseFilter) {
   }

   @Override
   public JSONObject unassignLicense(Long directoryID, JSONArray unassignLicenseFilter) {
      return null;
   }

   @Override
   public JSONObject unassignLicenseToDirectoryUsers(Long directoryID, JSONArray userIDs) {
      return null;
   }

   @Override
   public JSONObject assignLicenseToAllUsers(Long directoryID) {
      return null;
   }

   @Override
   public JSONObject assignLicenseToUsers(Long directoryID, JSONArray userIDs) {
      return null;
   }

   @Override
   public JSONObject assignLicenseToCSVUsers(Long directoryID, JSONArray emailIDs) {
      return null;
   }

   @Override
   public JSONObject unassignLicenseToCSVUsers(Long directoryID, JSONArray emailIDs) {
      return null;
   }

   @Override
   public void unassignLicenseToDeletedUsers(Long directoryID) {
   }

   @Override
   public Integer getActiveUsersCount(Long directoryID) {
      return null;
   }

   @Override
   public JSONObject getMappedUserDetails(Long loginId, String logonName, ArrayList attributeList) {
      return null;
   }

   protected String getUniqueColumnName() {
      return "ID";
   }

   public String getDirectoryTableName() {
      return null;
   }
}
