package com.manageengine.idmf.fw.directory;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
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
import com.manageengine.idmf.fw.license.IDMLicenseHandler;
import com.manageengine.idmf.fw.reports.IDMReportUtils;
import com.manageengine.idmf.fw.reports.IDMReportsHandler;
import com.manageengine.idmf.fw.scheduler.IDMSchedulerHandler;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMDirectoryHandler {
   private static Logger logger = Logger.getLogger(IDMDirectoryHandler.class.getName());
   public static final String[] DIRECTORY_PARAMS = new String[]{
      "DAILY_SYNC_TIME_HOUR",
      "DAILY_SYNC_TIME_MIN",
      "LAST_SYNC_TIME",
      "EDIT_DIRECTORY_DISABLED",
      "DELETE_DIRECTORY_DISABLED",
      "DIRECTORY_PROVIDER",
      "DIRECTORY_DISPLAY_NAME",
      "DOMAIN_NAME",
      "SUB_DOMAIN"
   };

   public static JSONArray getDirectoryTypes() {
      String TYPE = IDMResources.ResourceType.DIRECTORY_TYPE.getResType();
      JSONArray directoryTypes = new JSONArray();

      try {
         SelectQuery directoryTypesQuery = new SelectQueryImpl(Table.getTable("IDMFDirectoryTypes"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "CREATION_PATH"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "IS_VISIBLE"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "LOGO_CLASS"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "MODIFICATION_PATH"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "PRIORITY"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "TAG_NAME"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "TYPE_DISPLAY_NAME"));
         directoryTypesQuery.addSortColumn(new SortColumn(Column.getColumn("IDMFDirectoryTypes", "PRIORITY"), true));
         DataObject directoryTypesDO = CommonUtil.getPersistence(new boolean[0]).get(directoryTypesQuery);
         if (directoryTypesDO.containsTable("IDMFDirectoryTypes")) {
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            Iterator<Row> directoryTypeItr = directoryTypesDO.getRows("IDMFDirectoryTypes");

            while (directoryTypeItr.hasNext()) {
               Row directoryTypeRow = directoryTypeItr.next();
               JSONObject directoryTypeAttrs = DBUtil.getRowAsJSON(directoryTypeRow);
               directoryTypeAttrs.put("TYPE_DISPLAY_NAME", rb.getString(directoryTypeAttrs.getString("TYPE_DISPLAY_NAME")));
               directoryTypeAttrs.put("IS_CONFIGURED", isDirectoryTypeConfigured(directoryTypeAttrs.getLong("DIRECTORY_TYPE_ID")));
               JSONObject directoryType = new JSONObject();
               directoryType.put("id", directoryTypeAttrs.get("DIRECTORY_TYPE_ID"));
               directoryType.put("type", TYPE);
               directoryType.put("attributes", directoryTypeAttrs);
               directoryTypes.put(directoryType);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Error occurred while getting directory types :: " + var9.getMessage(), (Throwable)var9);
      }

      return directoryTypes;
   }

   public static JSONArray getDirectoryTypeDetails() {
      String TYPE = IDMResources.ResourceType.DIRECTORY_TYPE.getResType();
      JSONArray directoryTypeList = new JSONArray();

      try {
         SelectQuery directoryTypesQuery = new SelectQueryImpl(Table.getTable("IDMFDirectoryTypes"));
         directoryTypesQuery.addSelectColumn(Column.getColumn("IDMFDirectoryTypes", "*"));
         DataObject directoryTypesDO = CommonUtil.getPersistence(new boolean[0]).get(directoryTypesQuery);
         if (directoryTypesDO.containsTable("IDMFDirectoryTypes")) {
            Iterator<Row> directoryTypeItr = directoryTypesDO.getRows("IDMFDirectoryTypes");

            while (directoryTypeItr.hasNext()) {
               Row directoryTypeRow = directoryTypeItr.next();
               JSONObject directoryTypeObj = DBUtil.getRowAsJSON(directoryTypeRow);
               directoryTypeList.put(directoryTypeObj);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error occurred while getting directory type details :: " + var7.getMessage(), (Throwable)var7);
      }

      return directoryTypeList;
   }

   public static boolean isDirectoryTypeConfigured(Long directoryTypeId) {
      try {
         DataObject directoriesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFDirectories", new Criteria(Column.getColumn("IDMFDirectories", "DIRECTORY_TYPE_ID"), directoryTypeId, 0));
         if (directoriesDO.containsTable("IDMFDirectories")) {
            return true;
         }
      } catch (DataAccessException var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }

      return false;
   }

   public static JSONObject getDirectoryTypeDetails(Long directoryTypeId) {
      String TYPE = IDMResources.ResourceType.DIRECTORY_TYPE.getResType();
      JSONObject directoryType = null;

      try {
         DataObject directoryTypesDO = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFDirectoryTypes", "DIRECTORY_TYPE_ID", directoryTypeId);
         if (!directoryTypesDO.isEmpty() && directoryTypesDO.containsTable("IDMFDirectoryTypes")) {
            Row row = directoryTypesDO.getFirstRow("IDMFDirectoryTypes");
            JSONObject directoryTypeAttrs = DBUtil.getRowAsJSON(row);
            directoryType = new JSONObject();
            directoryType.put("id", directoryTypeId);
            directoryType.put("type", TYPE);
            directoryType.put("attributes", directoryTypeAttrs);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return directoryType;
   }

   public static JSONObject getDirectoryTypeDetailsForTagName(String tagName) {
      String TYPE = IDMResources.ResourceType.DIRECTORY_TYPE.getResType();
      JSONObject directoryType = null;

      try {
         DataObject directoryTypesDO = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFDirectoryTypes", "TAG_NAME", tagName);
         if (!directoryTypesDO.isEmpty() && directoryTypesDO.containsTable("IDMFDirectoryTypes")) {
            Row row = directoryTypesDO.getFirstRow("IDMFDirectoryTypes");
            JSONObject directoryTypeAttrs = DBUtil.getRowAsJSON(row);
            directoryType = new JSONObject();
            directoryType.put("id", directoryTypeAttrs.getLong("DIRECTORY_TYPE_ID"));
            directoryType.put("type", TYPE);
            directoryType.put("attributes", directoryTypeAttrs);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return directoryType;
   }

   public static JSONObject getDirectoryTypeForDirectory(Long directoryID) {
      String TYPE = IDMResources.ResourceType.DIRECTORY_TYPE.getResType();
      JSONObject directoryType = null;

      try {
         Criteria criteria = new Criteria(new Column("IDMFDirectories", "DIRECTORY_ID"), directoryID, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("IDMFDirectories");
         tableList.add("IDMFDirectoryTypes");
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tableList, criteria);
         if (!dataObject.isEmpty() && dataObject.containsTable("IDMFDirectoryTypes")) {
            Row directoryTypeRow = dataObject.getFirstRow("IDMFDirectoryTypes");
            JSONObject directoryTypeAttrs = DBUtil.getRowAsJSON(directoryTypeRow);
            directoryType = new JSONObject();
            directoryType.put("id", directoryTypeAttrs.getLong("DIRECTORY_TYPE_ID"));
            directoryType.put("type", TYPE);
            directoryType.put("attributes", directoryTypeAttrs);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var8);
      }

      return directoryType;
   }

   public static Long getDirectoryID(String directoryName) {
      Long directoryID = null;

      try {
         Criteria criteria = new Criteria(new Column("IDMFDirectories", "DIRECTORY_NAME"), directoryName, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectories", criteria);
         if (!dataObject.isEmpty()) {
            Row directoryRow = dataObject.getFirstRow("IDMFDirectories");
            directoryID = (Long)directoryRow.get("DIRECTORY_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var5);
      }

      return directoryID;
   }

   public static String getDirectoryName(Long directoryID) {
      String directoryName = null;

      try {
         Criteria criteria = new Criteria(new Column("IDMFDirectories", "DIRECTORY_ID"), directoryID, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectories", criteria);
         if (!dataObject.isEmpty()) {
            Row directoryRow = dataObject.getFirstRow("IDMFDirectories");
            directoryName = (String)directoryRow.get("DIRECTORY_NAME");
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var5);
      }

      return directoryName;
   }

   public static JSONObject getDirectories() {
      String TYPE = IDMResources.ResourceType.DIRECTORY.getResType();
      JSONObject resp = new JSONObject();
      JSONArray directories = new JSONArray();
      JSONArray included = null;
      ADSResourceBundle rb = null;

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFDirectories");
         tablesList.add("IDMFDirectoryParams");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         SelectQuery directoriesQuery = QueryConstructor.get(
            tablesList, isLeftJoins, new Criteria(Column.getColumn("IDMFDirectoryParams", "PARAM_NAME"), DIRECTORY_PARAMS, 8)
         );
         DataObject directoriesDO = CommonUtil.getPersistence(new boolean[0]).get(directoriesQuery);
         if (!directoriesDO.isEmpty() && directoriesDO.containsTable("IDMFDirectories")) {
            rb = I18N.getInstance().getBundle();
            Iterator<Row> it = directoriesDO.getRows("IDMFDirectories");

            while (it.hasNext()) {
               Row r = it.next();
               JSONObject directoryAttrs = DBUtil.getRowAsJSON(r);
               if (directoriesDO.containsTable("IDMFDirectoryParams")) {
                  Iterator<Row> pit = directoriesDO.getRows(
                     "IDMFDirectoryParams", new Criteria(Column.getColumn("IDMFDirectoryParams", "DIRECTORY_ID"), directoryAttrs.get("DIRECTORY_ID"), 0)
                  );

                  while (pit.hasNext()) {
                     Row pr = pit.next();
                     if (!pr.get("PARAM_NAME").equals("DIRECTORY_ID") && !pr.get("PARAM_NAME").equals("DIRECTORY_TYPE_ID")) {
                        directoryAttrs.put((String)pr.get("PARAM_NAME"), pr.get("PARAM_VALUE"));
                     }
                  }
               }

               JSONObject directoryTypeAttrs = getDirectoryTypeDetails(directoryAttrs.getLong("DIRECTORY_TYPE_ID"));
               IDMDirectory directoryImpl = (IDMDirectory)Class.forName(directoryTypeAttrs.getJSONObject("attributes").getString("IMPL_CLASS")).newInstance();
               JSONObject schedulerConfig = getSchedulerConfig(directoryAttrs.getLong("DIRECTORY_ID"));
               JSONObject directorySchedulerConfigAttrs = IDMSchedulerHandler.getSchedulerConfiguration(schedulerConfig.getLong("SCHEDULER_CONFIG_ID"));
               if (directorySchedulerConfigAttrs == null) {
                  directoryAttrs.put("LAST_SYNCED_STATUS", rb.getString("idmf.directory_settings.directory.list.sync_status.config_incomplete"));
                  directoryAttrs.put("SYNC_SETUP", false);
               } else {
                  directoryAttrs.put("DAILY_SYNC_TIME_HOUR", directorySchedulerConfigAttrs.get("TIME_OF_DAY"));
                  directoryAttrs.put("DAILY_SYNC_TIME_MIN", directorySchedulerConfigAttrs.get("MIN_OF_HOUR"));
                  directoryAttrs.put("DAILY_SYNC_TIME_SEC", directorySchedulerConfigAttrs.get("SEC_OF_MIN"));
                  directoryAttrs.put("SYNC_SETUP", true);
                  getLastDirectorySyncDetails(directoryAttrs.getLong("DIRECTORY_ID"), directoryAttrs);
               }

               JSONObject directory = new JSONObject();
               JSONObject relationship = new JSONObject();
               if (included == null) {
                  included = new JSONArray();
               }

               directoryImpl.setAdditionalAttributes(directoryAttrs.getLong("DIRECTORY_ID"), directoryAttrs, relationship, included);
               relationship.put(
                  "directory-type",
                  JSONAPIUtil.getResourceObject(JSONAPIUtil.getResourceObject("directory-types", directoryAttrs.get("DIRECTORY_TYPE_ID").toString()))
               );
               directory.put("id", directoryAttrs.get("DIRECTORY_ID"));
               directory.put("type", TYPE);
               directory.put("attributes", directoryAttrs);
               directory.put("relationships", relationship);
               directories.put(directory);
            }
         }

         resp.put("data", directories);
         if (included != null) {
            resp.put("included", included);
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, var18.getMessage(), (Throwable)var18);
      }

      logger.log(Level.INFO, "Fetched all details of all directories - {0}", new Object[]{resp.toString()});
      return resp;
   }

   public static JSONObject getUniversalDirectoryReports(JSONObject request) {
      JSONObject response = new JSONObject();

      try {
         String TYPE = "";
         String resourceName = "";
         if (request.getString("REPORT_TYPE").equals("ALL_USERS")) {
            TYPE = IDMResources.ResourceType.ZOHO_DIRECTORY_USER.getResType();
            resourceName = IDMResources.ResourceType.ZOHO_DIRECTORY_USER.getResType();
         } else if (request.getString("REPORT_TYPE").equals("ALL_GROUPS")) {
            TYPE = IDMResources.ResourceType.ZOHO_DIRECTORY_GROUP.getResType();
            resourceName = IDMResources.ResourceType.ZOHO_DIRECTORY_GROUP.getResType();
         }

         Integer pageNumber = request.optInt("PAGE_NUMBER", 1);
         Integer pageSize = request.optInt("PAGE_SIZE", 25);
         JSONObject resp = new JSONObject();
         JSONObject meta = new JSONObject();
         JSONArray users = new JSONArray();
         Connection connection = null;
         DataSet dataSet = null;

         try {
            JSONArray search = request.has("search") ? new JSONArray(request.getString("search")) : null;
            JSONArray filter = request.has("filter") ? new JSONArray(request.getString("filter")) : null;
            JSONObject requestParams = new JSONObject();
            requestParams.put("search", search);
            requestParams.put("filter", filter);
            requestParams.put("RESOURCE_NAME", resourceName);
            Row dataModelRow = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", resourceName);
            requestParams.put("RESOURCE_ID", dataModelRow.get("RESOURCE_ID"));
            SelectQuery query = IDMReportsHandler.generateResourceQuery(requestParams);
            String uniqueColumnName = "MAPPING_ID";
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
               }

               user.put("id", userAttributes.getLong(uniqueColumnName));
               user.put("type", TYPE);
               user.put("attributes", userAttributes);
               users.put(user);
            }

            resp.put("data", users).put("meta", meta);
         } catch (Exception var30) {
            logger.log(Level.SEVERE, var30.getMessage(), (Throwable)var30);
         } finally {
            com.manageengine.ads.fw.common.db.DBUtil.safeClose(null, dataSet, null, null, connection);
         }

         return resp;
      } catch (Exception var32) {
         logger.log(Level.SEVERE, "Exception occurred while getting Universal Directory Users :: " + var32.getMessage(), (Throwable)var32);
         return response;
      }
   }

   public static boolean isDirectoryUser(String loginName) {
      return isDirectoryUser(loginName, null);
   }

   public static boolean isDirectoryUser(String loginName, String directoryName) {
      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFDirectories");
         tablesList.add("IDMFDirectoryParams");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         SelectQuery query = null;
         if (directoryName != null) {
            query = QueryConstructor.get(tablesList, isLeftJoins, new Criteria(Column.getColumn("IDMFDirectories", "DIRECTORY_NAME"), directoryName, 0));
         } else {
            query = QueryConstructor.get(tablesList, isLeftJoins, (Criteria)null);
         }

         DataObject directoriesDO = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!directoriesDO.isEmpty() && directoriesDO.containsTable("IDMFDirectories")) {
            Iterator<Row> it = directoriesDO.getRows("IDMFDirectories");

            while (it.hasNext()) {
               Row r = it.next();
               JSONObject directoryAttrs = DBUtil.getRowAsJSON(r);
               JSONObject directoryTypeAttrs = getDirectoryTypeDetails(directoryAttrs.getLong("DIRECTORY_TYPE_ID"));
               IDMDirectory directoryImpl = (IDMDirectory)Class.forName(directoryTypeAttrs.getJSONObject("attributes").getString("IMPL_CLASS")).newInstance();
               if (directoryImpl.isDirectoryUser(loginName)) {
                  return true;
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }

      return false;
   }

   public static ArrayList<String> getUsersDirectories(String loginName) {
      ArrayList<String> configuredDirectoryNames = new ArrayList<>();

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFDirectories");
         tablesList.add("IDMFDirectoryParams");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, (Criteria)null);
         DataObject directoriesDO = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!directoriesDO.isEmpty() && directoriesDO.containsTable("IDMFDirectories")) {
            Iterator<Row> it = directoriesDO.getRows("IDMFDirectories");

            while (it.hasNext()) {
               Row r = it.next();
               JSONObject directoryAttrs = DBUtil.getRowAsJSON(r);
               JSONObject directoryTypeAttrs = getDirectoryTypeDetails(directoryAttrs.getLong("DIRECTORY_TYPE_ID"));
               IDMDirectory directoryImpl = (IDMDirectory)Class.forName(directoryTypeAttrs.getJSONObject("attributes").getString("IMPL_CLASS")).newInstance();
               if (directoryImpl.isDirectoryUser(loginName)) {
                  configuredDirectoryNames.add(directoryAttrs.getString("DIRECTORY_NAME"));
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }

      return configuredDirectoryNames;
   }

   public static JSONObject addDirectory(JSONObject directoryDetails) {
      JSONObject resp = new JSONObject();

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject directoryDO = persistence.constructDataObject();
         Row directoryRow = new Row("IDMFDirectories");
         directoryRow.set("DIRECTORY_NAME", directoryDetails.getString("DIRECTORY_NAME"));
         directoryRow.set("DIRECTORY_TYPE_ID", directoryDetails.getLong("DIRECTORY_TYPE_ID"));
         directoryDO.addRow(directoryRow);
         if (directoryDetails.has("directory-params") && directoryDetails.getJSONObject("directory-params").length() > 0) {
            JSONObject directoryParams = directoryDetails.getJSONObject("directory-params");
            Iterator<String> it = directoryParams.keys();

            while (it.hasNext()) {
               String key = it.next();
               Row paramRow = new Row("IDMFDirectoryParams");
               paramRow.set("DIRECTORY_ID", directoryRow.get("DIRECTORY_ID"));
               paramRow.set("PARAM_NAME", key);
               paramRow.set("PARAM_VALUE", directoryParams.get(key));
               directoryDO.addRow(paramRow);
            }
         }

         persistence.add(directoryDO);
         resp.put("id", (Long)directoryRow.get("DIRECTORY_ID"));
      } catch (DataAccessException var9) {
         logger.log(Level.SEVERE, "Exception occurred while adding a directory entry :: " + var9.getMessage(), (Throwable)var9);
      }

      return resp;
   }

   public static void updateDirectory(Long directoryId, JSONObject data) {
      try {
         JSONObject attributes = data.getJSONObject("attributes");
         JSONObject relationships = data.getJSONObject("relationships");
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFDirectories");
         tablesList.add("IDMFDirectoryParams");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria dirCrit = new Criteria(Column.getColumn("IDMFDirectories", "DIRECTORY_ID"), directoryId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, dirCrit);
         DataObject directoriesDO = CommonUtil.getPersistence(new boolean[0]).get(query);
         Row directoryRow = directoriesDO.getFirstRow("IDMFDirectories");
         String directoryName = attributes.optString("DIRECTORY_NAME").trim();
         directoryRow.set("DIRECTORY_NAME", directoryName);
         directoryRow.set("DIRECTORY_TYPE_ID", relationships.getJSONObject("directory-type").getJSONObject("data").getLong("id"));
         directoriesDO.updateRow(directoryRow);
         Iterator<String> it = attributes.keys();

         while (it.hasNext()) {
            String key = it.next();
            Row pr = directoriesDO.getRow("IDMFDirectoryParams", new Criteria(Column.getColumn("IDMFDirectoryParams", "PARAM_NAME"), key, 0));
            if (pr == null) {
               pr = new Row("IDMFDirectoryParams");
               pr.set("DIRECTORY_ID", directoryRow.get("DIRECTORY_ID"));
               pr.set("PARAM_NAME", key);
               pr.set("PARAM_VALUE", attributes.get(key));
               directoriesDO.addRow(pr);
            } else {
               pr.set("PARAM_VALUE", attributes.get(key));
               directoriesDO.updateRow(pr);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).update(directoriesDO);
      } catch (DataAccessException var14) {
         logger.log(Level.SEVERE, var14.getMessage(), (Throwable)var14);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
      }
   }

   public static Long getDirectoryTypeIdByTagName(String tagName) {
      return (Long)com.manageengine.ads.fw.common.db.DBUtil.getColumnValue(
         "IDMFDirectoryTypes", "DIRECTORY_TYPE_ID", new Criteria(new Column("IDMFDirectoryTypes", "TAG_NAME"), tagName, 0)
      );
   }

   public static JSONObject getDirectoryDetails(Long directoryID) {
      JSONObject data = null;

      try {
         JSONObject directoryTypeAttrs = getDirectoryTypeForDirectory(directoryID);
         IDMDirectory directoryImpl = (IDMDirectory)Class.forName(directoryTypeAttrs.getJSONObject("attributes").getString("IMPL_CLASS")).newInstance();
         data = directoryImpl.getDirectoryDetails(directoryID);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var4);
      }

      return data;
   }

   public static JSONObject getDirectoryParams(Long directoryID) {
      JSONObject directoryParams = null;

      try {
         DataObject directoryParamDO = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFDirectoryParams", "DIRECTORY_ID", directoryID);
         directoryParams = getDirectoryParams(directoryParamDO);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception while getting DirectoryParams :: ", (Throwable)var3);
      }

      return directoryParams;
   }

   private static JSONObject getDirectoryParams(DataObject dataObject) {
      JSONObject directoryParams = null;

      try {
         if (!dataObject.isEmpty()) {
            directoryParams = new JSONObject();
            Iterator<Row> directoryParamRows = dataObject.getRows("IDMFDirectoryParams");

            while (directoryParamRows.hasNext()) {
               Row paramRow = directoryParamRows.next();
               String paramName = (String)paramRow.get("PARAM_NAME");
               String paramValue = (String)paramRow.get("PARAM_VALUE");
               directoryParams.put(paramName, paramValue);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " Exception while getting DirectoryParams :: ", (Throwable)var6);
      }

      return directoryParams;
   }

   public static JSONObject getDirectoryDetails(String directoryName) {
      JSONObject directoryData = null;

      try {
         DataObject directoryDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFDirectories", new Criteria(new Column("IDMFDirectories", "DIRECTORY_NAME"), directoryName, 0));
         if (!directoryDO.isEmpty()) {
            Row directoryRow = directoryDO.getFirstRow("IDMFDirectories");
            directoryData = DBUtil.getRowAsJSON(directoryRow);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while getting Directory :: ", (Throwable)var4);
      }

      return directoryData;
   }

   public static void getLastDirectorySyncDetails(Long directoryId, JSONObject directoryAttrs) {
      JSONObject lastSyncDetails = getLastDirectorySyncInfo(directoryId);
      if (lastSyncDetails == null) {
         try {
            directoryAttrs.put("LAST_SYNCHED_STATUS", "idmf.directory_settings.directory.list.sync_status.config_complete_schedule_notrun");
         } catch (Exception var6) {
            logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
         }
      } else {
         try {
            directoryAttrs.put("SYNC_STATUS", lastSyncDetails.get("SYNC_STATUS"));
            if (directoryAttrs.getLong("SYNC_STATUS") == IDMDirectoryHandler.SYNC_STATUS.FAILURE) {
               directoryAttrs.put("LAST_SYNC_TIME", IDMCommonUtil.convertDateToTimeZone((Long)lastSyncDetails.get("SYNC_START_TIME")));
               if (lastSyncDetails.has("SYNC_STATUS_MESSAGE")) {
                  JSONArray errorsArr = new JSONArray();
                  errorsArr.put(
                     JSONAPIUtil.getBaseErrorObject(I18N.getInstance().getBundle().getString("idmf.directory_settings.directory.list.sync_status.failure"))
                  );
                  JSONArray errorsArray = new JSONArray(lastSyncDetails.getString("SYNC_STATUS_MESSAGE"));

                  for (int i = 0; i < errorsArray.length(); i++) {
                     errorsArr.put(JSONAPIUtil.getErrorObject(String.valueOf(i), I18N.getInstance().getBundle().getString(errorsArray.getString(i))));
                  }

                  directoryAttrs.put("LAST_SYNCHED_STATUS", errorsArr);
               } else {
                  directoryAttrs.put("LAST_SYNCHED_STATUS", "idmf.directory_settings.directory.list.sync_status.failure");
               }
            } else if (directoryAttrs.getLong("SYNC_STATUS") == IDMDirectoryHandler.SYNC_STATUS.INVALID_GRANT
               || directoryAttrs.getLong("SYNC_STATUS") == IDMDirectoryHandler.SYNC_STATUS.INVALID_SUBDOMAIN) {
               directoryAttrs.put("LAST_SYNC_TIME", IDMCommonUtil.convertDateToTimeZone((Long)lastSyncDetails.get("SYNC_START_TIME")));
               directoryAttrs.put("LAST_SYNCHED_STATUS", "idmf.directory_settings.directory.list.sync_status.invalid_grant");
            } else if (directoryAttrs.getLong("SYNC_STATUS") == IDMDirectoryHandler.SYNC_STATUS.QUEUED) {
               directoryAttrs.put("LAST_SYNCHED_STATUS", "idmf.directory_settings.directory.list.sync_status.queued");
            } else if (directoryAttrs.getLong("SYNC_STATUS") == IDMDirectoryHandler.SYNC_STATUS.RUNNING) {
               directoryAttrs.put("LAST_SYNCHED_STATUS", "idmf.directory_settings.directory.list.sync_status.running");
            } else {
               directoryAttrs.put("LAST_SYNC_TIME", IDMCommonUtil.convertDateToTimeZone((Long)lastSyncDetails.get("SYNC_START_TIME")));
               directoryAttrs.put("LAST_SYNCHED_STATUS", "idmf.directory_settings.directory.list.sync_status.success");
            }
         } catch (Exception var7) {
            logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         }
      }
   }

   public static JSONObject getImportDetailsForDirectory(Long directoryId) {
      JSONObject importDetails = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject directoryTypeAttrs = getDirectoryTypeForDirectory(directoryId);
         String directoryType = rb.getString(directoryTypeAttrs.getJSONObject("attributes").getString("TYPE_DISPLAY_NAME"));
         importDetails.put("DIRECTORY_TYPE", directoryType);
         importDetails.put("IMPORT_TYPE", IDMReportUtils.UserImportType.valueOf("DIRECTORY").toString());
      } catch (Exception var5) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var5);
      }

      return importDetails;
   }

   public static JSONObject getLastDirectorySyncInfo(Long directoryId) {
      JSONObject lastSyncDetails = null;
      SelectQuery query = new SelectQueryImpl(Table.getTable("IDMFDirectorySyncDetails"));
      query.addSelectColumn(Column.getColumn("IDMFDirectorySyncDetails", "*"));
      query.setCriteria(new Criteria(Column.getColumn("IDMFDirectorySyncDetails", "DIRECTORY_ID"), directoryId, 0));
      query.setRange(new Range(1, 1));
      query.addSortColumn(new SortColumn(Column.getColumn("IDMFDirectorySyncDetails", "SYNC_START_TIME"), false));
      Connection connection = null;
      DataSet dataSet = null;

      try {
         RelationalAPI relationalAPI = DBHandler.getRelationalAPI(new String[0]);
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            lastSyncDetails = JSONUtil.datasetToJson(dataSet, new ADSResourceBundle[0]);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      } finally {
         com.manageengine.ads.fw.common.db.DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return lastSyncDetails;
   }

   public static void deletePreviousDirectorySyncData(Long directoryID) {
      try {
         JSONObject directoryTypeAttrs = getDirectoryTypeForDirectory(directoryID);
         IDMDirectory directoryImpl = (IDMDirectory)Class.forName(directoryTypeAttrs.getJSONObject("attributes").getString("IMPL_CLASS")).newInstance();
         directoryImpl.deletePreviousDirectorySyncData(directoryID);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }
   }

   public static void updateDataStoreParams(Long authTokenID, JSONObject params) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Iterator<String> it = params.keys();

         while (it.hasNext()) {
            String key = it.next();
            Row paramRow = new Row("IDMFDataStoreParams");
            paramRow.set("DATASTORE_ID", authTokenID);
            paramRow.set("PARAM_NAME", key);
            paramRow.set("PARAM_VALUE", params.get(key));
            dataObject.addRow(paramRow);
         }

         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static Criteria getDatastoreTypeCrit(String typeHandler) {
      return new Criteria(Column.getColumn("IDMFDataStore", "DATASTORE_TYPE"), typeHandler, 0);
   }

   public static JSONObject getDataStoreParams(Long dataStoreID) {
      return getDataStoreParams(dataStoreID, null);
   }

   public static JSONObject getDataStoreParams(Long dataStoreID, String paramName) {
      JSONObject dataStoreParams = new JSONObject();

      try {
         Criteria cri = new Criteria(Column.getColumn("IDMFDataStoreParams", "DATASTORE_ID"), dataStoreID, 0);
         if (paramName != null) {
            Criteria keyCrit = new Criteria(Column.getColumn("IDMFDataStoreParams", "PARAM_NAME"), paramName, 0);
            cri = keyCrit.and(cri);
         }

         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFDataStoreParams", cri);
         if (dataObject.containsTable("IDMFDataStoreParams")) {
            Iterator<Row> it = dataObject.getRows("IDMFDataStoreParams");

            while (it.hasNext()) {
               Row row = it.next();
               String cParamName = (String)row.get("PARAM_NAME");
               dataStoreParams.put(cParamName, row.get("PARAM_VALUE"));
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return dataStoreParams;
   }

   public static JSONObject getAuthToken(String id, String type) {
      JSONObject authToken = new JSONObject();

      try {
         DataObject authTokenDO = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFDataStore", "UNIQUE_ID", id);
         if (authTokenDO.containsTable("IDMFDataStore")) {
            Row authTokenRow = authTokenDO.getFirstRow("IDMFDataStore");
            String status = (String)authTokenRow.get("STATUS");
            if (status != null && status.length() > 0) {
               JSONArray errors = new JSONArray();
               errors.put(JSONAPIUtil.getBaseErrorObject(I18N.getInstance().getBundle().getString(status)));
               authToken.put("errors", errors);
            } else {
               JSONObject authTokenAttrs = new JSONObject();
               authTokenAttrs.put("IS_CODE_RECEIVED", authTokenRow.get("CODE") != null);
               authToken.put("id", id);
               authToken.put("type", type);
               authToken.put("attributes", authTokenAttrs);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error occurred while getting auth token details :: " + var7.getMessage(), (Throwable)var7);
      }

      return authToken;
   }

   public static void updateAuthToken(JSONObject request) {
      try {
         String id = request.getString("state");
         DataObject dataObject = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFDataStore", "UNIQUE_ID", id);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("IDMFDataStore");
            String dataStoreType = row.get("DATASTORE_TYPE").toString();
            JSONObject directoryTypeInfo = getDirectoryTypeDetailsForTagName(dataStoreType);
            JSONObject typeAttrs = directoryTypeInfo.getJSONObject("attributes");
            IDMCloudDirectory directoryImpl = (IDMCloudDirectory)Class.forName(typeAttrs.getString("IMPL_CLASS")).newInstance();
            directoryImpl.updateToken(request);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var8);
      }
   }

   public static void deleteDirectory(Long directoryID) {
      try {
         DataObject dirDO = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFDirectories", "DIRECTORY_ID", directoryID);
         Row dirRow = dirDO.getFirstRow("IDMFDirectories");
         CommonUtil.getPersistence(new boolean[0]).delete(dirRow);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }
   }

   public static DataObject getSchedulerDataObject(Long scheduleId) {
      DataObject jobDataObject = null;

      try {
         jobDataObject = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFDirectoryScheduler", "SCHEDULER_CONFIG_ID", scheduleId);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var3);
      }

      return jobDataObject;
   }

   public static JSONObject getSchedulerConfig(Long directoryID) {
      JSONObject scheduleConfig = null;

      try {
         logger.log(Level.INFO, "Fetching Scheduler Config details of directory - {0}", new Object[]{directoryID});
         List<String> tableList = new ArrayList<>();
         tableList.add("IDMFSchedulerConfig");
         tableList.add("IDMFDirectoryScheduler");
         Criteria cri = new Criteria(Column.getColumn("IDMFDirectoryScheduler", "DIRECTORY_ID"), directoryID, 0);
         cri = cri.and(
            new Criteria(Column.getColumn("IDMFSchedulerConfig", "SCHEDULER_TYPE"), IDMSchedulerHandler.SCHEDULER_TYPE.DAILY.getSchedulerTypeId(), 0)
         );
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tableList, cri);
         if (dataObject.containsTable("IDMFSchedulerConfig") && dataObject.containsTable("IDMFDirectoryScheduler")) {
            Row schedulerConfigRow = dataObject.getFirstRow("IDMFSchedulerConfig");
            scheduleConfig = DBUtil.getRowAsJSON(schedulerConfigRow);
            Row directorySchedulerRow = dataObject.getFirstRow("IDMFDirectoryScheduler");
            scheduleConfig = DBUtil.getRowAsJSON(directorySchedulerRow, scheduleConfig);
         } else {
            logger.log(Level.INFO, "No Scheduler Config details available for directory - {0}", new Object[]{directoryID});
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var7);
      }

      return scheduleConfig;
   }

   public static void applyManageLicenseCriteria(Long directoryID, Long scheduleConfigID) {
      JSONObject directoryLicenseSchedulerConfig = IDMLicenseHandler.getLicenseSchedulerConfig(directoryID);

      try {
         if (directoryLicenseSchedulerConfig != null && directoryLicenseSchedulerConfig.getBoolean("IS_ENABLED")) {
            JSONObject licenseFilter = new JSONObject(directoryLicenseSchedulerConfig.getString("FILTER_PARAMS"));
            if (licenseFilter.has("UNMANAGE_LICENSE")) {
               IDMDirectoryUtils.unassignLicense(directoryID, licenseFilter.getJSONArray("UNMANAGE_LICENSE"));
            }

            if (licenseFilter.has("MANAGE_LICENSE")) {
               IDMDirectoryUtils.assignLicense(directoryID, scheduleConfigID, licenseFilter.getJSONArray("MANAGE_LICENSE"));
            }
         } else {
            IDMDirectoryUtils.assignLicense(directoryID, scheduleConfigID, null);
         }
      } catch (JSONException var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }
   }

   public static Row addDirectorySchedulerEntry(JSONObject schedulerConfig) throws DataAccessException {
      Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
      DataObject schedulerDO = persistence.constructDataObject();
      Row schedulerRow = JSONUtil.convertJSONToRow("IDMFDirectoryScheduler", schedulerConfig);
      schedulerDO.addRow(schedulerRow);
      persistence.add(schedulerDO);
      return schedulerRow;
   }

   public static Row addDirectorySyncDetailsEntry(JSONObject syncDetails) throws DataAccessException {
      Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
      DataObject syncDetailsDO = persistence.constructDataObject();
      Row syncDetailsRow = JSONUtil.convertJSONToRow("IDMFDirectorySyncDetails", syncDetails);
      syncDetailsDO.addRow(syncDetailsRow);
      persistence.add(syncDetailsDO);
      return syncDetailsRow;
   }

   public static DataObject updateSyncDetails(Row schedulerRow, Long syncStatus, Long syncStartTime) {
      DataObject syncDataObject = null;

      try {
         Criteria cri = new Criteria(Column.getColumn("IDMFDirectorySyncDetails", "SCHEDULE_ID"), schedulerRow.get("SCHEDULER_CONFIG_ID"), 0);
         cri = cri.and(new Criteria(Column.getColumn("IDMFDirectorySyncDetails", "SYNC_STATUS"), IDMDirectoryHandler.SYNC_STATUS.QUEUED, 0));
         syncDataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFDirectorySyncDetails", cri);
         Row syncDetailsRow = syncDataObject.containsTable("IDMFDirectorySyncDetails") ? syncDataObject.getFirstRow("IDMFDirectorySyncDetails") : null;
         if (syncDetailsRow != null) {
            syncDetailsRow.set("SYNC_STATUS", syncStatus);
            syncDetailsRow.set("SYNC_START_TIME", syncStartTime);
            syncDataObject.updateRow(syncDetailsRow);
         } else {
            syncDetailsRow = new Row("IDMFDirectorySyncDetails");
            syncDetailsRow.set("SCHEDULE_ID", schedulerRow.get("SCHEDULER_CONFIG_ID"));
            syncDetailsRow.set("DIRECTORY_ID", schedulerRow.get("DIRECTORY_ID"));
            syncDetailsRow.set("SYNC_TYPE", schedulerRow.get("SYNC_TYPE"));
            syncDetailsRow.set("SYNC_STATUS", syncStatus);
            syncDetailsRow.set("SYNC_START_TIME", syncStartTime);
            syncDataObject.addRow(syncDetailsRow);
         }

         CommonUtil.getPersistence(new boolean[0]).update(syncDataObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var6);
      }

      return syncDataObject;
   }

   public static void updateSyncProps(DataObject syncDataObject, Row syncDetailsRow, Long syncEndTime) {
      try {
         if (!syncDetailsRow.get("SYNC_STATUS").equals(IDMDirectoryHandler.SYNC_STATUS.FAILURE)) {
            syncDetailsRow.set("SYNC_STATUS", IDMDirectoryHandler.SYNC_STATUS.SUCCESS);
         }

         syncDetailsRow.set("SYNC_END_TIME", syncEndTime);
         syncDataObject.updateRow(syncDetailsRow);
         CommonUtil.getPersistence(new boolean[0]).update(syncDataObject);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var4);
      }
   }

   public static DataObject getDataStoreDataObject(String id) throws DataAccessException {
      ArrayList<String> tablesList = new ArrayList<>();
      tablesList.add("IDMFDataStore");
      tablesList.add("IDMFDataStoreParams");
      boolean[] isLeftJoins = new boolean[tablesList.size()];
      Arrays.fill(isLeftJoins, true);
      SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, new Criteria(Column.getColumn("IDMFDataStore", "UNIQUE_ID"), id, 0));
      return CommonUtil.getPersistence(new boolean[0]).get(query);
   }

   public static String getRestApiURL(String restApiName, JSONObject headers, ArrayList<String> params) {
      String restApiEndPointURL = null;
      String restApiURLPath = null;

      try {
         SelectQuery restAPIURLPathsQuery = new SelectQueryImpl(Table.getTable("IDMFExternalRestAPIURLPaths"));
         restAPIURLPathsQuery.addJoin(
            new Join("IDMFExternalRestAPIURLPaths", "IDMFExternalRestAPIURLs", new String[]{"REST_API_URL_ID"}, new String[]{"REST_API_URL_ID"}, 2)
         );
         restAPIURLPathsQuery.setCriteria(new Criteria(Column.getColumn("IDMFExternalRestAPIURLPaths", "REST_API_URL_PATH_NAME"), restApiName, 0));
         restAPIURLPathsQuery.addSelectColumn(Column.getColumn("IDMFExternalRestAPIURLs", "*"));
         restAPIURLPathsQuery.addSelectColumn(Column.getColumn("IDMFExternalRestAPIURLPaths", "*"));
         DataObject restApiDataObject = CommonUtil.getPersistence(new boolean[0]).get(restAPIURLPathsQuery);
         Row endPointRow = restApiDataObject.getFirstRow("IDMFExternalRestAPIURLs");
         Row pathRow = restApiDataObject.getFirstRow("IDMFExternalRestAPIURLPaths");
         restApiEndPointURL = (String)endPointRow.get("REST_API_URL_BASE_PATH");
         restApiURLPath = (String)pathRow.get("REST_API_URL_PATH");
         DataObject restApiParamsDataObject = com.manageengine.ads.fw.common.db.DBUtil.getDataObject(
            "IDMFExternalRestAPIURLPathParams", "REST_API_URL_PATH_ID", pathRow.get("REST_API_URL_PATH_ID")
         );
         if (restApiParamsDataObject.containsTable("IDMFExternalRestAPIURLPathParams")) {
            Iterator paramsItr = restApiParamsDataObject.getRows("IDMFExternalRestAPIURLPathParams");

            while (paramsItr.hasNext()) {
               Row paramRow = (Row)paramsItr.next();
               if ((Long)paramRow.get("PATH_PARAM_TYPE") == 1L) {
                  headers.put((String)paramRow.get("PATH_PARAM_NAME"), paramRow.get("PATH_PARAM_VALUE"));
               } else if ((Long)paramRow.get("PATH_PARAM_TYPE") == 2L) {
                  params.add((String)paramRow.get("PATH_PARAM_NAME"));
                  params.add((String)paramRow.get("PATH_PARAM_VALUE"));
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Error occurred while getting rest api details :: " + var12.getMessage(), (Throwable)var12);
      }

      return restApiEndPointURL + restApiURLPath;
   }

   public static void objectsToRows(JSONObject data, Row objRow) throws Exception {
      Iterator<String> itr = data.keys();

      while (itr.hasNext()) {
         String key = itr.next();
         JSONObject value = data.getJSONObject(key);
         Object columnValue = value.get("DIRECTORY_COLUMN_VALUE") != JSONObject.NULL ? value.get("DIRECTORY_COLUMN_VALUE") : null;
         objRow.set(key, columnValue);
      }
   }

   public static void addScheduler(Long directoryID, JSONObject schedulerConfig) {
      try {
         JSONObject schedulerConfigValues = new JSONObject();
         schedulerConfigValues.put("SCHEDULER_NAME", schedulerConfig.getString("SCHEDULER_NAME"));
         schedulerConfigValues.put("SCHEDULER_CLASS_NAME", schedulerConfig.getString("SCHEDULER_CLASS_NAME"));
         schedulerConfigValues.put("SCHEDULER_TYPE", IDMSchedulerHandler.SCHEDULER_TYPE.DAILY.getSchedulerTypeId());
         Row schedulerConfigRow = IDMSchedulerHandler.addSchedulerConfigEntry(schedulerConfigValues);
         JSONObject directorySchedulerConfigValues = new JSONObject();
         directorySchedulerConfigValues.put("DIRECTORY_ID", directoryID);
         directorySchedulerConfigValues.put("SCHEDULER_CONFIG_ID", schedulerConfigRow.get("SCHEDULER_CONFIG_ID"));
         directorySchedulerConfigValues.put("SYNC_TYPE", IDMDirectoryHandler.SYNC_TYPE.FULL_SYNC);
         addDirectorySchedulerEntry(directorySchedulerConfigValues);
         Long scheduleConfigID = (Long)schedulerConfigRow.get("SCHEDULER_CONFIG_ID");
         schedulerConfig.put("SCHEDULER_CONFIG_ID", scheduleConfigID);
         IDMSchedulerHandler.createCalendarScheduler(schedulerConfig);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static void deleteScheduler(Long directoryID) {
      try {
         JSONObject schedulerConfig = getSchedulerConfig(directoryID);
         Long schedulerConfigID = schedulerConfig.getLong("SCHEDULER_CONFIG_ID");
         CommonUtil.getPersistence(new boolean[0]).delete(new Criteria(Column.getColumn("IDMFSchedulerConfig", "SCHEDULER_CONFIG_ID"), schedulerConfigID, 0));
         IDMSchedulerHandler.deleteScheduler(schedulerConfigID);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }
   }

   public static boolean isSyncRunningForDirectory(Long directoryID) {
      boolean isRunning = false;

      try {
         DataObject dataObject = getRunningSyncDetailsDOForDirectory(directoryID);
         if (dataObject != null) {
            isRunning = true;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return isRunning;
   }

   public static DataObject getRunningSyncDetailsDOForDirectory(Long directoryID) {
      DataObject dataObject = null;

      try {
         Criteria schedulerCrit = new Criteria(Column.getColumn("IDMFDirectorySyncDetails", "DIRECTORY_ID"), directoryID, 0);
         SelectQuery query = new SelectQueryImpl(Table.getTable("IDMFDirectorySyncDetails"));
         query.addSelectColumn(Column.getColumn("IDMFDirectorySyncDetails", "*"));
         query.setCriteria(schedulerCrit);
         query.setRange(new Range(1, 1));
         query.addSortColumn(new SortColumn(Column.getColumn("IDMFDirectorySyncDetails", "SYNC_START_TIME"), false));
         dataObject = CommonUtil.getPersistence(new boolean[0]).get(query);
         JSONObject scheudlerDetails = DBUtil.getRowAsJSON(dataObject.getFirstRow("IDMFDirectorySyncDetails"));
         if (scheudlerDetails.getLong("SYNC_STATUS") != IDMDirectoryHandler.SYNC_STATUS.QUEUED
            && scheudlerDetails.getLong("SYNC_STATUS") != IDMDirectoryHandler.SYNC_STATUS.RUNNING) {
            dataObject = null;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return dataObject;
   }

   public static void updateScheduler(Long directoryID, String dailySyncHour, String dailySyncMin) {
      try {
         JSONObject schedulerConfig = getSchedulerConfig(directoryID);
         schedulerConfig.put("HOURS", dailySyncHour)
            .put("MINUTES", dailySyncMin)
            .put("SCHEDULER_TYPE", IDMSchedulerHandler.SCHEDULER_TYPE.DAILY.getSchedulerTypeId());
         IDMSchedulerHandler.updateScheduler(schedulerConfig.getLong("SCHEDULER_CONFIG_ID"), schedulerConfig);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }
   }

   public static class SYNC_REPORTS_TYPE {
      public static final Long AZURE_USERS = 0L;
      public static final Long AZURE_DELETED_USERS = 0L;
      public static final Long AZURE_DOMAINS = 1L;
      public static final Long AZURE_GROUPS = 2L;
      public static final Long GSUITE_USERS = 3L;
      public static final Long GSUITE_DELETED_USERS = 0L;
      public static final Long GSUITE_DOMAINS = 4L;
      public static final Long GSUITE_GROUPS = 5L;
   }

   public static class SYNC_STATUS {
      public static final Long QUEUED = 0L;
      public static final Long RUNNING = 1L;
      public static final Long FAILURE = 2L;
      public static final Long SUCCESS = 3L;
      public static final Long STOPPING = 5L;
      public static final Long STOPPED = 6L;
      public static final Long INVALID_GRANT = 7L;
      public static final Long INVALID_SUBDOMAIN = 8L;
   }

   public static class SYNC_TYPE {
      public static final Long FULL_SYNC = 1L;
      public static final Long DELTA_SYNC = 2L;
   }
}
