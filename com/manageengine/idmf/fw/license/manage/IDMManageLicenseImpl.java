package com.manageengine.idmf.fw.license.manage;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.directory.IDMDirectory;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.license.IDMLicenseHandler;
import com.manageengine.idmf.fw.reports.IDMReportsHandler;
import com.manageengine.idmf.fw.scheduler.IDMSchedulerHandler;
import com.manageengine.idmf.fw.user.IDMManageUserHandler;
import java.sql.Connection;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMManageLicenseImpl implements IDMManageLicenseInterface {
   public static Logger logger = Logger.getLogger(IDMManageLicenseImpl.class.getName());
   public static final String MANAGE_LICENSE_SCHEDULER_CLASS_NAME = "com.manageengine.idmf.fw.license.manage.IDMManageLicenseSchedule";
   public static final String MANAGE_LICENSE_SCHEDULER_NAME = "Manage License Scheduler";

   @Override
   public JSONObject getDirectoriesLicenseDetails() {
      String TYPE = IDMResources.ResourceType.DIRECTORY.getResType();
      JSONObject resp = new JSONObject();
      JSONArray directories = new JSONArray();

      try {
         SelectQuery directoriesQuery = DBUtil.getJoinQuery("IDMFDirectories", "IDMFDirectoryTypes", "DIRECTORY_TYPE_ID", "DIRECTORY_TYPE_ID", 2, null);
         directoriesQuery.addSelectColumn(Column.getColumn("IDMFDirectories", "*"));
         directoriesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "*"));
         DataObject directoriesDO = CommonUtil.getPersistence(new boolean[0]).get(directoriesQuery);
         Iterator directoriesItr = directoriesDO.getRows("IDMFDirectories");

         while (directoriesItr.hasNext()) {
            Row directoryRow = (Row)directoriesItr.next();
            Row directoryTypeRow = directoriesDO.getRow(
               "IDMFDirectoryTypes", new Criteria(Column.getColumn("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID"), directoryRow.get("DIRECTORY_TYPE_ID"), 0)
            );
            IDMDirectory directoryImpl = (IDMDirectory)Class.forName((String)directoryTypeRow.get("IMPL_CLASS")).newInstance();
            JSONObject directoryAttrs = com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(directoryRow);
            directoryAttrs.put("TOTAL_USERS", directoryImpl.getActiveUsersCount((Long)directoryRow.get("DIRECTORY_ID")));
            directoryAttrs.put("MANAGED_USERS", IDMLicenseHandler.getManagedUsersCountForDirectory((Long)directoryRow.get("DIRECTORY_ID")));
            JSONObject licenseSchedulerConfig = IDMLicenseHandler.getLicenseSchedulerConfig((Long)directoryRow.get("DIRECTORY_ID"));
            if (licenseSchedulerConfig != null) {
               JSONObject schedulerConfigAttrs = IDMSchedulerHandler.getSchedulerConfiguration(licenseSchedulerConfig.getLong("SCHEDULER_CONFIG_ID"));
               JSONObject paramsObj = new JSONObject(licenseSchedulerConfig.getString("FILTER_PARAMS"));
               JSONArray manageLicenseFilter = paramsObj.has("MANAGE_LICENSE") ? paramsObj.getJSONArray("MANAGE_LICENSE") : new JSONArray();
               JSONArray unmanageLicenseFilter = paramsObj.has("UNMANAGE_LICENSE") ? paramsObj.getJSONArray("UNMANAGE_LICENSE") : new JSONArray();
               directoryAttrs.put("MANAGE_LICENSE_FILTER", manageLicenseFilter);
               directoryAttrs.put("UNMANAGE_LICENSE_FILTER", unmanageLicenseFilter);
               directoryAttrs.put("SCHEDULE_ID", licenseSchedulerConfig.getLong("SCHEDULE_ID"));
               directoryAttrs.put("IS_LICENSE_SCHEDULE_ENABLED", licenseSchedulerConfig.getBoolean("IS_ENABLED"));
               directoryAttrs.put("SCHEDULE_TYPE", licenseSchedulerConfig.getLong("SCHEDULER_TYPE"));
               directoryAttrs.put("SCHEDULE_TIME_HOUR", schedulerConfigAttrs.getInt("TIME_OF_DAY"));
               directoryAttrs.put("SCHEDULE_TIME_MIN", schedulerConfigAttrs.getInt("MIN_OF_HOUR"));
               if (licenseSchedulerConfig.getLong("SCHEDULER_TYPE") == IDMSchedulerHandler.SCHEDULER_TYPE.WEEKLY.getSchedulerTypeId()) {
                  directoryAttrs.put("SCHEDULE_WEEK", schedulerConfigAttrs.getInt("DAY_OF_WEEK"));
               } else if (licenseSchedulerConfig.getLong("SCHEDULER_TYPE") == IDMSchedulerHandler.SCHEDULER_TYPE.MONTHLY.getSchedulerTypeId()) {
                  directoryAttrs.put("SCHEDULE_MONTH", schedulerConfigAttrs.getInt("DATE_OF_MONTH"));
               }
            } else {
               directoryAttrs.put("MANAGE_LICENSE_FILTER", new JSONArray());
               directoryAttrs.put("UNMANAGE_LICENSE_FILTER", new JSONArray());
            }

            JSONObject directory = new JSONObject();
            directory.put("id", directoryRow.get("DIRECTORY_ID"));
            directory.put("type", TYPE);
            directory.put("attributes", directoryAttrs);
            directories.put(directory);
         }

         resp.put("data", directories);
      } catch (Exception var16) {
         logger.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
      }

      return resp;
   }

   @Override
   public JSONObject getManagedUsers(JSONObject request) {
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
         String resourceName = "licensed-users";
         JSONObject requestParams = new JSONObject();
         requestParams.put("search", search);
         requestParams.put("RESOURCE_NAME", resourceName);
         Row dataModelRow = (Row)DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", resourceName);
         requestParams.put("RESOURCE_ID", dataModelRow.get("RESOURCE_ID"));
         SelectQuery query = IDMReportsHandler.generateResourceQuery(requestParams);
         Criteria cri = query.getCriteria();
         Criteria criteria = new Criteria(Column.getColumn("IDMFUsers", "DIRECTORY_ID"), directoryID, 0);
         if (cri != null) {
            criteria = criteria.and(cri);
         }

         query.setCriteria(criteria);
         Range range = DBUtil.constructRange(pageNumber, pageSize);
         int totalCount = (int)DBUtilHandler.getTotalCount(query);
         JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
         query.setRange(range);
         RelationalAPI relationalAPI = DBHandler.getRelationalAPI(new String[0]);
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject userAttributes = JSONUtil.datasetToJson(dataSet, new ADSResourceBundle[0]);
            JSONObject user = new JSONObject();
            user.put("id", userAttributes.getLong("USER_ID"));
            user.put("type", TYPE);
            user.put("attributes", userAttributes);
            users.put(user);
         }

         resp.put("data", users);
         resp.put("meta", meta);
      } catch (Exception var26) {
         logger.log(Level.SEVERE, var26.getMessage(), (Throwable)var26);
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return resp;
   }

   @Override
   public JSONObject unassignLicenseToAllUsers(Long directoryID) {
      JSONObject resp = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         StringBuilder remarks = new StringBuilder();
         JSONArray errors = new JSONArray();
         DataObject usersDO = DBUtil.getDataObject("IDMFUsers", "DIRECTORY_ID", directoryID);
         Iterator userRows = usersDO.getRows("IDMFUsers");

         while (userRows.hasNext()) {
            JSONObject data = new JSONObject();
            Row userRow = (Row)userRows.next();
            data.put("id", userRow.get("USER_ID"));
            JSONObject deletedUserDetails = IDMManageUserHandler.deleteUser(data);
            if (deletedUserDetails.has("ERROR")) {
               errors.put(
                  JSONAPIUtil.getErrorObject(
                     deletedUserDetails.optString("DISPLAY_NAME", deletedUserDetails.getString("LOGIN_NAME")), deletedUserDetails.getString("ERROR")
                  )
               );
            } else {
               remarks.append(deletedUserDetails.optString("DISPLAY_NAME", deletedUserDetails.getString("LOGIN_NAME"))).append(", ");
            }
         }

         if (remarks.length() > 0) {
            int lastIndex = remarks.lastIndexOf(",");
            if (lastIndex == remarks.length() - 2) {
               remarks = remarks.deleteCharAt(lastIndex);
            }

            lastIndex = remarks.lastIndexOf(",");
            if (lastIndex >= 0) {
               remarks.replace(lastIndex, lastIndex + 1, " " + rb.getString("idmf.common.conj.and"));
            }

            resp.put("remarks", remarks.toString());
         }

         if (errors.length() > 0) {
            errors.put(JSONAPIUtil.getBaseErrorObject("idmf.admin.manage_license.unassign_license.status_msg.error_occurred"));
            resp.put("errors", errors);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }

      return resp;
   }

   @Override
   public JSONObject unassignLicenseToUsers(JSONArray userIDs) {
      StringBuilder remarks = new StringBuilder();
      JSONObject resp = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONArray errors = new JSONArray();

         for (int itr = 0; itr < userIDs.length(); itr++) {
            JSONObject data = new JSONObject();
            data.put("id", Long.parseLong(userIDs.getString(itr)));
            JSONObject deletedUserDetails = IDMManageUserHandler.deleteUser(data);
            if (deletedUserDetails.has("ERROR")) {
               errors.put(
                  JSONAPIUtil.getErrorObject(
                     deletedUserDetails.optString("DISPLAY_NAME", deletedUserDetails.getString("LOGIN_NAME")), deletedUserDetails.getString("ERROR")
                  )
               );
            } else {
               remarks.append(deletedUserDetails.optString("DISPLAY_NAME", deletedUserDetails.getString("LOGIN_NAME"))).append(", ");
            }
         }

         if (remarks.length() > 0) {
            int lastIndex = remarks.lastIndexOf(",");
            if (lastIndex == remarks.length() - 2) {
               remarks = remarks.deleteCharAt(lastIndex);
            }

            lastIndex = remarks.lastIndexOf(",");
            if (lastIndex >= 0) {
               remarks.replace(lastIndex, lastIndex + 1, " " + rb.getString("idmf.common.conj.and"));
            }

            resp.put("remarks", remarks.toString());
         }

         if (errors.length() > 0) {
            errors.put(JSONAPIUtil.getBaseErrorObject("idmf.admin.manage_license.unassign_license.status_msg.error_occurred"));
            resp.put("errors", errors);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      }

      return resp;
   }

   @Override
   public JSONObject updateDirectoryLicenseConfig(JSONObject request) {
      JSONObject resp = new JSONObject();
      JSONObject data = null;

      try {
         data = request.getJSONObject("data");
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         JSONObject schedulerConfig = new JSONObject();
         JSONObject filterParams = request.getJSONObject("CRITERIA");
         JSONObject schedulerDetails = request.getJSONObject("SCHEDULE_INFO");
         Long schedulerTypeId = schedulerDetails.getLong("SCHEDULE_TYPE");
         String schedulerName = "Manage License Scheduler - " + data.getLong("id");
         IDMSchedulerHandler.SCHEDULER_TYPE schedulerType = IDMSchedulerHandler.SCHEDULER_TYPE.getSchedulerType(schedulerTypeId);
         if (schedulerType == IDMSchedulerHandler.SCHEDULER_TYPE.WEEKLY) {
            schedulerConfig.put("DAYS_OF_WEEK", new int[]{schedulerDetails.getInt("SCHEDULE_WEEK")});
         } else if (schedulerType == IDMSchedulerHandler.SCHEDULER_TYPE.MONTHLY) {
            schedulerConfig.put("DATES_OF_MONTH", new int[]{schedulerDetails.getInt("SCHEDULE_MONTH")});
         }

         schedulerConfig.put("SCHEDULER_CLASS_NAME", "com.manageengine.idmf.fw.license.manage.IDMManageLicenseSchedule");
         schedulerConfig.put("HOURS", schedulerDetails.get("SCHEDULE_TIME_HOUR"));
         schedulerConfig.put("MINUTES", schedulerDetails.get("SCHEDULE_TIME_MIN"));
         schedulerConfig.put("SCHEDULER_TYPE", schedulerTypeId);
         schedulerConfig.put("SCHEDULE_FREQUENCY", schedulerType.toString());
         schedulerConfig.put("START_INSTANTLY", false);
         Criteria schedulerCriteria = new Criteria(Column.getColumn("IDMFSchedulerConfig", "SCHEDULER_NAME"), schedulerName, 0);
         SelectQuery schedulerQuery = DBUtil.getJoinQuery(
            "IDMFSchedulerConfig", "IDMFLicenseSchedulerConfig", "SCHEDULER_CONFIG_ID", "SCHEDULE_ID", 2, schedulerCriteria
         );
         schedulerQuery.addSelectColumn(Column.getColumn("IDMFSchedulerConfig", "*"));
         schedulerQuery.addSelectColumn(Column.getColumn("IDMFLicenseSchedulerConfig", "*"));
         DataObject schedulerDO = persistence.get(schedulerQuery);
         Row schedulerConfigRow;
         if (!schedulerDO.containsTable("IDMFSchedulerConfig")) {
            schedulerConfigRow = new Row("IDMFSchedulerConfig");
            schedulerConfigRow.set("SCHEDULER_NAME", schedulerName);
            schedulerConfigRow.set("SCHEDULER_CLASS_NAME", schedulerConfig.getString("SCHEDULER_CLASS_NAME"));
            schedulerConfigRow.set("SCHEDULER_TYPE", schedulerTypeId);
            schedulerDO.addRow(schedulerConfigRow);
            Row licenseSchedulerRow = new Row("IDMFLicenseSchedulerConfig");
            licenseSchedulerRow.set("DIRECTORY_ID", data.getLong("id"));
            licenseSchedulerRow.set("SCHEDULE_ID", schedulerConfigRow.get("SCHEDULER_CONFIG_ID"));
            licenseSchedulerRow.set("FILTER_PARAMS", filterParams.toString());
            licenseSchedulerRow.set("IS_ENABLED", true);
            schedulerDO.addRow(licenseSchedulerRow);
            persistence.add(schedulerDO);
            schedulerConfig.put("SCHEDULER_CONFIG_ID", schedulerConfigRow.get("SCHEDULER_CONFIG_ID"));
            IDMSchedulerHandler.createCalendarScheduler(schedulerConfig);
            this.postUpdate(com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(schedulerConfigRow));
         } else {
            schedulerConfig.put("HOURS", String.valueOf(schedulerDetails.getInt("SCHEDULE_TIME_HOUR")));
            schedulerConfig.put("MINUTES", String.valueOf(schedulerDetails.getInt("SCHEDULE_TIME_MIN")));
            schedulerConfigRow = schedulerDO.getFirstRow("IDMFSchedulerConfig");
            if (schedulerTypeId.equals(schedulerConfigRow.get("SCHEDULER_TYPE"))) {
               IDMSchedulerHandler.updateScheduler((Long)schedulerConfigRow.get("SCHEDULER_CONFIG_ID"), schedulerConfig);
               Row licenseSchedulerRow = schedulerDO.getFirstRow("IDMFLicenseSchedulerConfig");
               licenseSchedulerRow.set("FILTER_PARAMS", filterParams.toString());
               if (request.getBoolean("IS_ENABLED") != (Boolean)licenseSchedulerRow.get("IS_ENABLED")) {
                  boolean isSuccess = IDMSchedulerHandler.enableDisableScheduler(
                     (Long)schedulerConfigRow.get("SCHEDULER_CONFIG_ID"), request.getBoolean("IS_ENABLED")
                  );
                  if (isSuccess) {
                     licenseSchedulerRow.set("IS_ENABLED", request.getBoolean("IS_ENABLED"));
                  }
               }

               schedulerDO.updateRow(licenseSchedulerRow);
            } else {
               schedulerConfigRow.set("SCHEDULER_TYPE", schedulerTypeId);
               schedulerDO.updateRow(schedulerConfigRow);
               schedulerConfig.put("HOURS", String.valueOf(schedulerDetails.getInt("SCHEDULE_TIME_HOUR")));
               schedulerConfig.put("MINUTES", String.valueOf(schedulerDetails.getInt("SCHEDULE_TIME_MIN")));
               IDMSchedulerHandler.updateScheduler((Long)schedulerConfigRow.get("SCHEDULER_CONFIG_ID"), schedulerConfig);
            }

            persistence.update(schedulerDO);
         }

         if (request.getBoolean("RUN_NOW")) {
            if (filterParams.has("UNMANAGE_LICENSE")) {
               resp = IDMDirectoryUtils.unassignLicense(data.getLong("id"), filterParams.getJSONArray("UNMANAGE_LICENSE"));
            }

            if (filterParams.has("MANAGE_LICENSE")) {
               IDMDirectoryUtils.assignLicense(
                  data.getLong("id"), (Long)schedulerConfigRow.get("SCHEDULER_CONFIG_ID"), filterParams.getJSONArray("MANAGE_LICENSE")
               );
            }
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
      }

      return resp;
   }

   public void postUpdate(JSONObject data) {
   }
}
