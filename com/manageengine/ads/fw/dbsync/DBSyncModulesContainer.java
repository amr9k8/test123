package com.manageengine.ads.fw.dbsync;

import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.executors.processor.extended.CommonFixedThreadExecutor;
import com.manageengine.ads.fw.common.executors.processor.queue.priority.Priority;
import com.manageengine.ads.fw.common.executors.processor.queue.priority.PriorityQueueFieldRunnable;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DBSyncModulesContainer {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   private static Map<String, String> moduleTableMap;
   private static Map<String, JSONObject> tableColumnMap = new HashMap<>();
   private static Map<String, JSONObject> moduleColumnMap = new HashMap<>();
   private static Map<String, String> referenceMap = new HashMap<>();
   private static Map<String, List<String>> tableUniqueColumnsMap = new HashMap<>();
   private static Map<String, List<String>> moduleUniqueColumnsMap = new HashMap<>();
   private static JSONObject synchronizationDetails = null;
   private static List<String> republishableModules = getRepublishableModules();
   private static String moduleDetails = null;
   protected static int batchSyncEventCount = -1;
   protected static int batchSyncRowCount = -1;
   protected static String[] modules = null;

   public static List getPublicationTables(String... modules) {
      List publicationTables = new ArrayList();

      try {
         Persistence p = CommonUtil.getPersistence();
         List<String> tables = new ArrayList<>();
         tables.add("ADSDBSTableFilter");
         tables.add("ADSDBSyncModules");
         Criteria criteria = null;
         if (modules.length > 0) {
            criteria = new Criteria(Column.getColumn("ADSDBSyncModules", "MODULE_NAME"), modules, 8);
         }

         DataObject dataObject = p.get("ADSDBSTableFilter", criteria);
         Iterator iterator = dataObject.getRows("ADSDBSTableFilter");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            publicationTables.add((String)row.get("TABLE_NAME"));
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return publicationTables;
   }

   public static Publisher getPublisher() {
      return (Publisher)getSynchronizationObject("PUBLISHER_CLASS");
   }

   public static Subscriber getSubscriber() {
      return (Subscriber)getSynchronizationObject("SUBSCRIBER_CLASS");
   }

   public static Distributor getDistributor() {
      return (Distributor)getSynchronizationObject("DISTRIBUTOR_CLASS");
   }

   public static Executor getExecutor() {
      return (Executor)getSynchronizationObject("EXECUTOR_CLASS");
   }

   public static Boolean canRepublish() {
      return Boolean.parseBoolean(getSynchronizationObject("REPUBLISH").toString());
   }

   public static JSONObject getLogFileConfiguration() throws Exception {
      JSONObject result = new JSONObject();
      result.put("LOG_FILE_PATH", getSynchronizationObject("LOG_FILE_PATH"));
      result.put("LOG_FILE_NAME", getSynchronizationObject("LOG_FILE_NAME"));
      result.put("LOG_FILE_SIZE", getSynchronizationObject("LOG_FILE_SIZE"));
      return result;
   }

   private static Object getSynchronizationObject(String requestType) {
      Object result = null;

      try {
         if (synchronizationDetails == null) {
            initializeSyncDetails();
         }

         if (requestType.indexOf("LOG_FILE") == -1 && !requestType.equals("REPUBLISH")) {
            String data = synchronizationDetails.optString(requestType, null);
            result = createInstance(data);
         } else if (requestType.equals("REPUBLISH")) {
            Boolean data = synchronizationDetails.getBoolean(requestType);
            result = data;
         } else {
            result = synchronizationDetails.optString(requestType, null);
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return result;
   }

   private static void initializeSyncDetails() {
      try {
         Persistence p = CommonUtil.getPersistence();
         DataObject dataObject = p.get("ADSDBSynchronization", (Criteria)null);
         Row row = dataObject.getFirstRow("ADSDBSynchronization");
         List columns = row.getColumns();
         synchronizationDetails = new JSONObject();

         for (Object column : columns) {
            String columnName = column.toString();
            synchronizationDetails.put(columnName, row.get(columnName).toString());
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }
   }

   private static Object createInstance(String className) throws Exception {
      return Class.forName(className).newInstance();
   }

   public static Map getPublicationCriteriaMap() {
      Map<String, JSONObject> result = new HashMap<>();

      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSDBSyncModules");
         tables.add("ADSDBSyncModuleColumns");
         tables.add("ADSDBSTableFilter");
         tables.add("ADSDBSColumnFilter");
         DataObject dataObject = CommonUtil.getPersistence().get(tables, (Criteria)null);
         Iterator moduleRows = dataObject.getRows("ADSDBSyncModules");
         JSONObject publicationCriteria = null;

         while (moduleRows.hasNext()) {
            publicationCriteria = new JSONObject();
            Row moduleRow = (Row)moduleRows.next();
            Long moduleId = (Long)moduleRow.get("DBS_MODULE_ID");
            Row tableFilterRow = dataObject.getRow("ADSDBSTableFilter", new Criteria(Column.getColumn("ADSDBSTableFilter", "DBS_MODULE_ID"), moduleId, 0));
            publicationCriteria.put("TABLE_NAME", (String)tableFilterRow.get("TABLE_NAME"));
            publicationCriteria.put("ALLOWED_OPERATION", tableFilterRow.get("ALLOWED_OPERATIONS").toString());
            Iterator moduleColumns = dataObject.getRows(
               "ADSDBSyncModuleColumns", new Criteria(Column.getColumn("ADSDBSyncModuleColumns", "DBS_MODULE_ID"), moduleId, 0)
            );
            JSONArray columnNames = new JSONArray();

            while (moduleColumns.hasNext()) {
               Row moduleColumn = (Row)moduleColumns.next();
               Long moduleColumnId = (Long)moduleColumn.get("DBS_MODULE_COLUMN_ID");
               Iterator columnFilterRows = dataObject.getRows(
                  "ADSDBSColumnFilter", new Criteria(Column.getColumn("ADSDBSColumnFilter", "DBS_MODULE_COLUMN_ID"), moduleColumnId, 0)
               );

               while (columnFilterRows.hasNext()) {
                  Row columnFilterRow = (Row)columnFilterRows.next();
                  columnNames.put((String)columnFilterRow.get("COLUMN_NAME"));
               }
            }

            publicationCriteria.put("COLUMNS", columnNames);
            result.put(publicationCriteria.optString("TABLE_NAME", null), publicationCriteria);
         }
      } catch (Exception var14) {
         out.log(Level.INFO, " ", (Throwable)var14);
      }

      return result;
   }

   public static List<String> getDistributedEventIdList() {
      List<String> distributedEventIndexList = new ArrayList<>();

      try {
         String tableName = "ADSDBSyncDistribution";
         Persistence p = CommonUtil.getPersistence();
         DataObject dataObject = p.get(tableName, (Criteria)null);
         Iterator iterator = dataObject.getRows(tableName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            distributedEventIndexList.add((String)row.get("LAST_EVENT_ID"));
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return distributedEventIndexList;
   }

   public static boolean storeDistributionDetails(Long productId, String lastReadEvent) {
      boolean result = false;

      try {
         String tableName = "ADSDBSyncDistribution";
         Criteria criteria = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0);
         Persistence p = CommonUtil.getPersistence();
         DataObject dataObject = p.get(tableName, criteria);
         Row row = null;
         if (dataObject.containsTable(tableName)) {
            if (CommonUtil.isProductIntegrated(productId)) {
               row = dataObject.getFirstRow(tableName);
               row.set("LAST_EVENT_ID", MetaDataUtil.convert(lastReadEvent, row.getColumnType("LAST_EVENT_ID")));
               dataObject.updateRow(row);
               p.update(dataObject);
            }

            result = true;
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return result;
   }

   public static Map<String, String> getLastSubscriptionDetails() {
      Map<String, String> result = new HashMap<>();

      try {
         Persistence p = CommonUtil.getPersistence();
         List tablesList = new ArrayList();
         tablesList.add("ADSDBSyncSubscription");
         tablesList.add("ADSProducts");
         tablesList.add("ADSProductDetails");
         DataObject dataObject = p.get(tablesList, (Criteria)null);
         Iterator iterator = dataObject.getRows("ADSDBSyncSubscription");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String serverName = row.get("PRODUCT_ID").toString();
            String transactionIndex = row.get("LAST_EVENT_ID").toString();
            result.put(serverName, transactionIndex);
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return result;
   }

   public static boolean storeSubscriptionDetails(Map<String, String> serverEventIdMap) {
      boolean result = false;

      try {
         for (String serverName : serverEventIdMap.keySet()) {
            String eventId = serverEventIdMap.get(serverName);
            storeSubscriptionDetails(serverName, eventId);
         }

         result = true;
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return result;
   }

   public static boolean storeSubscriptionDetails(String productId, String lastReadEventId) {
      boolean result = false;

      try {
         if (CommonUtil.isProductIntegrated(Long.parseLong(productId))) {
            Criteria criteria = new Criteria(Column.getColumn("ADSDBSyncSubscription", "PRODUCT_ID"), productId, 0);
            Persistence p = CommonUtil.getPersistence();
            DataObject dataObject = p.get("ADSDBSyncSubscription", criteria);
            Row row = dataObject.getFirstRow("ADSDBSyncSubscription");
            row.set("LAST_EVENT_ID", MetaDataUtil.convert(lastReadEventId, row.getColumnType("LAST_EVENT_ID")));
            dataObject.updateRow(row);
            p.update(dataObject);
         }

         result = true;
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return result;
   }

   public static Map<String, String> getTableModuleMap() {
      Map<String, String> tableModuleMap = new HashMap<>();

      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSDBSyncModules");
         tables.add("ADSDBSTableFilter");
         DataObject dataObject = CommonUtil.getPersistence().get(tables, (Criteria)null);
         Iterator moduleRows = dataObject.getRows("ADSDBSyncModules");

         while (moduleRows.hasNext()) {
            Row moduleRow = (Row)moduleRows.next();
            Long moduleId = (Long)moduleRow.get("DBS_MODULE_ID");
            String moduleName = (String)moduleRow.get("MODULE_NAME");
            String tableName = (String)dataObject.getValue(
               "ADSDBSTableFilter", "TABLE_NAME", new Criteria(Column.getColumn("ADSDBSTableFilter", "DBS_MODULE_ID"), moduleId, 0)
            );
            tableModuleMap.put(tableName, moduleName);
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return tableModuleMap;
   }

   public static List<String> getUniqueTableColumnsForModule(String moduleName) {
      if (tableUniqueColumnsMap.containsKey(moduleName)) {
         return tableUniqueColumnsMap.get(moduleName);
      } else {
         List<String> uniqueColumns = new ArrayList<>();

         try {
            List<String> tableNames = new ArrayList<>();
            tableNames.add("ADSDBSyncModules");
            tableNames.add("ADSDBSyncModuleColumns");
            tableNames.add("ADSDBSColumnFilter");
            Persistence p = CommonUtil.getPersistence();
            Criteria criteria = new Criteria(Column.getColumn("ADSDBSyncModules", "MODULE_NAME"), moduleName, 0);
            criteria = criteria.and(Column.getColumn("ADSDBSyncModuleColumns", "IS_UNIQUE"), true, 0);
            DataObject dataObject = p.get(tableNames, criteria);
            Iterator iterator = dataObject.getRows("ADSDBSColumnFilter");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               uniqueColumns.add((String)row.get("COLUMN_NAME"));
            }

            tableUniqueColumnsMap.put(moduleName, uniqueColumns);
         } catch (Exception var8) {
            out.log(Level.INFO, " ", (Throwable)var8);
         }

         return uniqueColumns;
      }
   }

   public static JSONObject getColumnSyncDetails(String tableName, String columnName) {
      JSONObject result = null;
      if (tableColumnMap.containsKey(tableName + columnName)) {
         return tableColumnMap.get(tableName + columnName);
      } else {
         try {
            List<String> tableNames = new ArrayList<>();
            Map<String, String> referenceTableMap = null;
            tableNames.add("ADSDBSyncModules");
            tableNames.add("ADSDBSyncModuleColumns");
            tableNames.add("ADSDBSReferenceTables");
            tableNames.add("ADSDBSReferenceColumns");
            tableNames.add("ADSDBSTableFilter");
            tableNames.add("ADSDBSColumnFilter");
            List<String> optionalTableNames = new ArrayList<>();
            optionalTableNames.add("ADSDBSReferenceTables");
            optionalTableNames.add("ADSDBSReferenceColumns");
            Persistence p = (Persistence)BeanUtil.lookup("Persistence");
            Criteria criteria = new Criteria(Column.getColumn("ADSDBSTableFilter", "TABLE_NAME"), tableName, 0);
            criteria = criteria.and(Column.getColumn("ADSDBSColumnFilter", "COLUMN_NAME"), columnName, 0);
            DataObject dataObject = p.get(tableNames, optionalTableNames, criteria);
            if (dataObject.containsTable("ADSDBSyncModuleColumns")) {
               result = new JSONObject();
               result.put("REFERENCE_TABLES", new JSONArray());
               result.put("REFERENCE_COLUMNS", new JSONArray());
               Row columnDetailsRow = dataObject.getFirstRow("ADSDBSyncModuleColumns");
               result.put("COLUMN_NAME", columnName);
               result.put("MODULE_COLUMN_NAME", (String)columnDetailsRow.get("COLUMN_NAME"));
               result.put("IS_UNIQUE", (Boolean)columnDetailsRow.get("IS_UNIQUE"));
            }

            if (dataObject.containsTable("ADSDBSReferenceTables")) {
               Iterator iterator = dataObject.getRows("ADSDBSReferenceTables");
               referenceTableMap = new HashMap<>();

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  referenceTableMap.put(row.get("REFERENCE_TABLE_ID").toString(), row.get("TABLE_NAME").toString());
                  result.accumulate("REFERENCE_TABLES", (String)row.get("TABLE_NAME"));
               }
            }

            if (dataObject.containsTable("ADSDBSReferenceColumns")) {
               new ArrayList();
               Iterator iterator = dataObject.getRows("ADSDBSReferenceColumns");

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  String referenceTableName = referenceTableMap.get(row.get("REFERENCE_TABLE_ID").toString());
                  result.accumulate("REFERENCE_COLUMNS", (String)row.get("COLUMN_NAME"));
               }
            }

            tableColumnMap.put(tableName + columnName, result);
         } catch (Exception var13) {
            out.log(Level.INFO, " ", (Throwable)var13);
         }

         return result;
      }
   }

   public static String getColumnValue(String tableName, String columnName, String columnValue, JSONObject columnSyncDetails) {
      String result = null;

      try {
         JSONArray referenceTables = columnSyncDetails.getJSONArray("REFERENCE_TABLES");
         JSONArray referenceColumns = columnSyncDetails.getJSONArray("REFERENCE_COLUMNS");
         if (referenceTables == null || referenceTables.length() == 0) {
            result = columnValue;
         } else if (columnValue != null) {
            List<String> referenceTablesList = new ArrayList<>();

            for (int i = 0; i < referenceTables.length(); i++) {
               referenceTablesList.add(referenceTables.optString(i, null));
            }

            Persistence p = (Persistence)BeanUtil.lookup("Persistence");
            String tableColumnName = getReferencedTableColumnName(tableName, columnName);
            Criteria criteria = new Criteria(Column.getColumn(tableColumnName.split("\\.")[0], tableColumnName.split("\\.")[1]), columnValue, 0);
            DataObject dataObject = p.get(referenceTablesList, criteria);

            for (int i = 0; i < referenceColumns.length(); i++) {
               String referenceColumn = referenceColumns.optString(i, null);
               String[] data = referenceColumn.split("\\.");
               String refTable = data[0];
               String refColumn = data[1];
               Row row = dataObject.getFirstRow(refTable);
               String referencevalue = row.get(refColumn).toString();
               if (result != null) {
                  result = result + "~" + referencevalue;
               } else {
                  result = referencevalue;
               }
            }
         }
      } catch (Exception var19) {
         out.log(Level.INFO, " ", (Throwable)var19);
      }

      return result;
   }

   public static Map<String, String> getModuleTableMap() {
      Map<String, String> moduleTableMap = new HashMap<>();

      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSDBSyncModules");
         tables.add("ADSDBSTableFilter");
         DataObject dataObject = CommonUtil.getPersistence().get(tables, (Criteria)null);
         Iterator moduleRows = dataObject.getRows("ADSDBSyncModules");

         while (moduleRows.hasNext()) {
            Row moduleRow = (Row)moduleRows.next();
            Long moduleId = (Long)moduleRow.get("DBS_MODULE_ID");
            String moduleName = (String)moduleRow.get("MODULE_NAME");
            String tableName = (String)dataObject.getValue(
               "ADSDBSTableFilter", "TABLE_NAME", new Criteria(Column.getColumn("ADSDBSTableFilter", "DBS_MODULE_ID"), moduleId, 0)
            );
            moduleTableMap.put(moduleName, tableName);
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return moduleTableMap;
   }

   public static JSONObject getColumnSyncDetailsForModule(String moduleName, String columnName) {
      JSONObject result = null;
      if (moduleColumnMap.containsKey(moduleName + columnName)) {
         return moduleColumnMap.get(moduleName + columnName);
      } else {
         try {
            List<String> tableNames = new ArrayList<>();
            tableNames.add("ADSDBSyncModules");
            tableNames.add("ADSDBSyncModuleColumns");
            tableNames.add("ADSDBSReferenceTables");
            tableNames.add("ADSDBSReferenceColumns");
            tableNames.add("ADSDBSTableFilter");
            tableNames.add("ADSDBSColumnFilter");
            List<String> optionalTableNames = new ArrayList<>();
            optionalTableNames.add("ADSDBSReferenceTables");
            optionalTableNames.add("ADSDBSReferenceColumns");
            Persistence p = (Persistence)BeanUtil.lookup("Persistence");
            Criteria criteria = new Criteria(Column.getColumn("ADSDBSyncModules", "MODULE_NAME"), moduleName, 0);
            criteria = criteria.and(Column.getColumn("ADSDBSyncModuleColumns", "COLUMN_NAME"), columnName, 0);
            DataObject dataObject = p.get(tableNames, optionalTableNames, criteria);
            if (dataObject.containsTable("ADSDBSColumnFilter")) {
               result = new JSONObject();
               Row columnDetailsRow = dataObject.getFirstRow("ADSDBSColumnFilter");
               result.put("COLUMN_NAME", (String)columnDetailsRow.get("COLUMN_NAME"));
               result.put("MODULE_COLUMN_NAME", columnName);
               result.put("REFERENCE_TABLES", new JSONArray());
               result.put("REFERENCE_COLUMNS", new JSONArray());
            }

            if (dataObject.containsTable("ADSDBSyncModuleColumns")) {
               Row columnDetailsRow = dataObject.getFirstRow("ADSDBSyncModuleColumns");
               result.put("IS_UNIQUE", (Boolean)columnDetailsRow.get("IS_UNIQUE"));
            }

            if (dataObject.containsTable("ADSDBSReferenceTables")) {
               new ArrayList();
               Iterator iterator = dataObject.getRows("ADSDBSReferenceTables");

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  result.accumulate("REFERENCE_TABLES", (String)row.get("TABLE_NAME"));
               }
            }

            if (dataObject.containsTable("ADSDBSReferenceColumns")) {
               new ArrayList();
               Iterator iterator = dataObject.getRows("ADSDBSReferenceColumns");

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  result.accumulate("REFERENCE_COLUMNS", (String)row.get("COLUMN_NAME"));
               }
            }

            moduleColumnMap.put(moduleName + columnName, result);
         } catch (Exception var11) {
            out.log(Level.INFO, " ", (Throwable)var11);
         }

         return result;
      }
   }

   public static String getColumnValueForExecutor(String tableName, String columnName, String columnValue, JSONObject columnSyncDetails) throws Exception {
      String result = null;
      JSONArray referenceTables = columnSyncDetails.getJSONArray("REFERENCE_TABLES");
      JSONArray referenceColumns = columnSyncDetails.getJSONArray("REFERENCE_COLUMNS");

      try {
         if (columnValue != null && !columnValue.equals("null")) {
            if (referenceTables != null && referenceTables.length() > 0) {
               List<String> referenceTableList = new ArrayList<>();
               String[] columnValues = columnValue.split("~");
               int index = 0;
               Persistence p = (Persistence)BeanUtil.lookup("Persistence");
               Criteria criteria = null;
               String referencedTableColumn = getReferencedTableColumnName(tableName, columnName);

               for (int i = 0; i < referenceTables.length(); i++) {
                  referenceTableList.add(referenceTables.optString(i, null));
               }

               for (int i = 0; i < referenceColumns.length(); i++) {
                  String referenceColumn = referenceColumns.optString(i, null);
                  String[] refColumnArray = referenceColumn.split("\\.");
                  String refTableName = refColumnArray[0];
                  String refColumnName = refColumnArray[1];
                  if (index == 0) {
                     criteria = new Criteria(Column.getColumn(refTableName, refColumnName), columnValues[index], 0);
                  } else {
                     criteria = criteria.and(Column.getColumn(refTableName, refColumnName), columnValues[index], 0);
                  }

                  index++;
               }

               DataObject dataObject = p.get(referenceTableList, criteria);
               Row row = dataObject.getFirstRow(referencedTableColumn.split("\\.")[0]);
               result = row.get(referencedTableColumn.split("\\.")[1]).toString();
            } else {
               result = columnValue;
            }
         }
      } catch (Exception var18) {
         out.log(Level.INFO, " ", (Throwable)var18);
      }

      return result;
   }

   private static String getReferencedTableColumnName(String tableName, String columnName) {
      String result = null;

      try {
         TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);

         for (ForeignKeyDefinition fkDefn : tableDefinition.getForeignKeyList()) {
            List<String> childColumns = fkDefn.childColumnNames();
            if (childColumns.contains(columnName)) {
               result = fkDefn.parentTableName() + "." + (String)fkDefn.parentColumnNames().get(0);
               break;
            }
         }
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return result;
   }

   public static List<String> getUniqueModuleColumnsForModule(String moduleName) {
      if (moduleUniqueColumnsMap.containsKey(moduleName)) {
         return moduleUniqueColumnsMap.get(moduleName);
      } else {
         List<String> uniqueColumns = new ArrayList<>();

         try {
            List<String> tableNames = new ArrayList<>();
            tableNames.add("ADSDBSyncModules");
            tableNames.add("ADSDBSyncModuleColumns");
            Persistence p = (Persistence)BeanUtil.lookup("Persistence");
            Criteria criteria = new Criteria(Column.getColumn("ADSDBSyncModules", "MODULE_NAME"), moduleName, 0);
            DataObject dataObject = p.get(tableNames, criteria);
            Iterator iterator = dataObject.getRows("ADSDBSyncModuleColumns");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               if (Boolean.parseBoolean(row.get("IS_UNIQUE").toString())) {
                  uniqueColumns.add(row.get("COLUMN_NAME").toString());
               }
            }

            moduleUniqueColumnsMap.put(moduleName, uniqueColumns);
         } catch (Exception var8) {
            out.log(Level.INFO, " ", (Throwable)var8);
         }

         return uniqueColumns;
      }
   }

   public static JSONArray getSubscriberList() {
      JSONArray result = new JSONArray();

      try {
         Persistence p = CommonUtil.getPersistence();
         DataObject dataObject = p.get("ADSDBSyncSubscription", (Criteria)null);
         Iterator iterator = dataObject.getRows("ADSDBSyncSubscription");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String productId = row.get("PRODUCT_ID").toString();
            result.put(productId);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return result;
   }

   public static JSONArray getActiveSubscriberList() {
      JSONArray result = new JSONArray();

      try {
         Persistence p = CommonUtil.getPersistence();
         List<String> tablesList = new ArrayList<>();
         tablesList.add("ADSProducts");
         tablesList.add("ADSProductDetails");
         tablesList.add("ADSDBSyncSubscription");
         DataObject dataObject = p.get(tablesList, (Criteria)null);
         Iterator<?> iterator = dataObject.getRows("ADSDBSyncSubscription");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String productId = row.get("PRODUCT_ID").toString();
            result.put(productId);
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return result;
   }

   public static void publishExistingData(String... modules) {
      publishExistingData(null, modules);
   }

   public static void publishExistingData(Long productId, String... modules) {
      publishExistingData(productId, false, modules);
   }

   public static void publishExistingData(Long productId, boolean publishForAllProducts, String... modules) {
      try {
         JSONArray events = getExistingEvents(productId, modules);
         addExistingEvent(events, publishForAllProducts, productId);
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   private static void addExistingEvent(JSONArray eventToAdd, boolean publishForAllProducts, Long productId) {
      String productName = productId != null ? CommonUtil.getProductName(productId.toString()) : null;
      JSONObject event = null;

      for (int i = 0; i < eventToAdd.length(); i++) {
         event = eventToAdd.getJSONObject(i);
         if (productId != null && !publishForAllProducts) {
            event.put("PUBLISHED_FOR", productName);
         }

         DBSyncLogHandler.addEvent(event);
      }
   }

   public static void forcePublishModules() {
      try {
         List<String> modules = new ArrayList<>();
         Criteria criteria = new Criteria(Column.getColumn("ADSDBSyncModules", "FORCE_PUBLISH"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSDBSyncModules", criteria);
         Iterator rows = dO.getRows("ADSDBSyncModules");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            modules.add((String)row.get("MODULE_NAME"));
         }

         if (modules.size() > 0) {
            publishExistingData(modules.toArray(new String[0]));
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   public static JSONArray getExistingEvents(String... modules) {
      return getExistingEvents(null, modules);
   }

   public static JSONArray getExistingEvents(Long productId, String... modules) {
      JSONArray events = new JSONArray();
      int batchSyncEventCount = DBSyncModulesContainer.batchSyncEventCount;

      try {
         Publisher publisher = getPublisher();
         List<String> publicationTables = getPublicationTables(modules);
         JSONObject eventToPublish = null;
         int batchSyncRowCount = DBSyncModulesContainer.batchSyncRowCount;

         for (String tableName : publicationTables) {
            Long totalRowCount = DBUtil.getCount(tableName, null);
            int limit = batchSyncEventCount == -1 ? totalRowCount.intValue() : batchSyncEventCount * batchSyncRowCount;

            for (int i = 0; i < totalRowCount; i += limit) {
               SelectQuery selectQueryImpl = new SelectQueryImpl(Table.getTable(tableName));
               selectQueryImpl.addSelectColumn(Column.getColumn(null, "*"));
               selectQueryImpl.setRange(new Range(i, limit));
               TableDefinition adsModules = MetaDataUtil.getTableDefinitionByName(tableName);
               List<String> adsModuleColumns = adsModules.getColumnNames();
               SortColumn sortColumn = new SortColumn(tableName, adsModuleColumns.get(0), true);
               selectQueryImpl.addSortColumn(sortColumn);
               DataObject dataObject = CommonUtil.getPersistenceLite().get(selectQueryImpl);
               Iterator it = dataObject.getRows(tableName);

               while (it.hasNext()) {
                  Row row = (Row)it.next();
                  Field field = row.getClass().getDeclaredField("operationIndex");
                  field.setAccessible(true);
                  field.set(row, 1);

                  try {
                     publisher.addRow(row);
                  } catch (Exception var22) {
                     out.log(Level.INFO, " ", (Throwable)var22);
                     out.log(Level.INFO, " Unable to Publish Row ... ");
                  }

                  if (productId != null && FeatureUtil.isFeatureEnabled(productId, "BATCH_UPDATE")) {
                     if (batchSyncRowCount != -1 && publisher.getEventRowCount() >= batchSyncRowCount) {
                        eventToPublish = publisher.getEventToPublish();
                        if (eventToPublish != null) {
                           events.put(eventToPublish);
                        }
                     }

                     if (events.length() >= batchSyncEventCount && productId != null) {
                        addExistingEvent(events, false, productId);
                        events = new JSONArray();
                     }
                  }
               }
            }

            eventToPublish = publisher.getEventToPublish();
            if (eventToPublish != null) {
               events.put(eventToPublish);
            }
         }
      } catch (Exception var23) {
         out.log(Level.INFO, " ", (Throwable)var23);
      }

      return events;
   }

   public static void executeEvents(JSONArray events) {
      if (events != null) {
         try {
            Executor executor = getExecutor();

            for (int i = 0; i < events.length(); i++) {
               JSONObject event = events.getJSONObject(i);
               JSONArray rows = event.getJSONArray("ROWS");

               for (int index = 0; index < rows.length(); index++) {
                  executor.execute(rows.getJSONObject(index));
               }
            }
         } catch (Exception var6) {
            out.log(Level.INFO, " ", (Throwable)var6);
         }
      }
   }

   public static JSONArray getAllEventsFromServer(Long productId) {
      JSONArray result = null;

      try {
         RestAPI restApi = new RestAPI();
         Properties properties = new Properties();
         properties.put("LAST_EVENT_ID", "0");
         restApi.execute(productId, "FETCH_EVENTS", properties);
         String responseText = restApi.getResponseText();
         if (responseText != null && !responseText.equals("null")) {
            result = new JSONArray(responseText);
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return result;
   }

   public static void resetSubscription(ArrayList<Long> productIds) {
      for (int i = 0; i < productIds.size(); i++) {
         storeSubscriptionDetails(productIds.get(i).toString(), "0");
      }
   }

   public static void resetDistribution(ArrayList<Long> productIds) {
      for (int i = 0; i < productIds.size(); i++) {
         storeDistributionDetails(productIds.get(i), "0");
      }
   }

   public static void resetSubscription() {
      try {
         Persistence p = CommonUtil.getPersistence();
         DataObject dataObject = p.get("ADSDBSyncSubscription", (Criteria)null);
         Iterator iterator = dataObject.getRows("ADSDBSyncSubscription");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            row.set("LAST_EVENT_ID", "0");
            dataObject.updateRow(row);
         }

         if (!dataObject.isEmpty()) {
            p.update(dataObject);
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   public static List<String> getRepublishableModules() {
      List<String> modules = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSDBSyncModules", "REPUBLISH"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSDBSyncModules", criteria);
         Iterator rows = dO.getRows("ADSDBSyncModules");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            modules.add((String)row.get("MODULE_NAME"));
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return modules;
   }

   public static JSONObject getRepublishableEvent(JSONObject event) {
      JSONArray republishableRows = new JSONArray();

      try {
         if (event != null && event.length() > 0) {
            JSONArray rows = event.getJSONArray("ROWS");
            if (rows != null) {
               for (int j = 0; j < rows.length(); j++) {
                  JSONObject row = rows.getJSONObject(j);
                  if (row != null && row.has("MODULE_NAME") && republishableModules.contains(row.optString("MODULE_NAME", null))) {
                     republishableRows.put(row);
                  }
               }
            }
         }

         if (republishableRows.length() == 0) {
            return null;
         }

         event.put("ROWS", republishableRows);
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return event;
   }

   public static JSONArray getDistributionProductIds() {
      JSONArray result = new JSONArray();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSProductDetails"));
         selectQuery.addJoin(new Join("ADSProductDetails", "ADSDBSyncDistribution", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 2));
         selectQuery.addJoin(new Join("ADSDBSyncDistribution", "ADSProductInfos", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1));
         selectQuery.addSelectColumn(new Column("ADSProductInfos", "PRODUCT_ID"));
         selectQuery.addSelectColumn(new Column("ADSProductInfos", "IS_ACTIVATED"));
         selectQuery.addSelectColumn(new Column("ADSDBSyncDistribution", "PRODUCT_ID"));
         selectQuery.addSelectColumn(new Column("ADSDBSyncDistribution", "DISTRIBUTION_ID"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         ArrayList nonDistributionProductIDList = new ArrayList();
         Iterator iterator = dataObject.getRows("ADSProductInfos");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Boolean isActivated = (Boolean)row.get("IS_ACTIVATED");
            if (isActivated != null && !isActivated) {
               nonDistributionProductIDList.add(row.get("PRODUCT_ID"));
            }
         }

         iterator = dataObject.getRows("ADSDBSyncDistribution");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long productId = (Long)row.get("PRODUCT_ID");
            if (!nonDistributionProductIDList.contains(productId)) {
               result.put(productId.toString());
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return result;
   }

   public static String getADSDBSyncParamValue(Long productId, String paramName) {
      try {
         String tableName = "ADSDBSyncParams";
         Criteria c = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "PARAM_NAME"), paramName, 0));
         Iterator it = DBUtil.getRows(tableName, c);
         if (it != null && it.hasNext()) {
            Row r = (Row)it.next();
            return (String)r.get("PARAM_VALUE");
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in getADSDBSyncParamValue:" + var7.getMessage());
      }

      return null;
   }

   public static void addNewSubscriber(Long productId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row subscriber = new Row("ADSDBSyncSubscription");
         subscriber.set("PRODUCT_ID", productId);
         subscriber.set("LAST_EVENT_ID", "0");
         dataObject.addRow(subscriber);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var3) {
         out.log(Level.SEVERE, "Exception while adding new subscriber-" + var3);
      }
   }

   public static void addNewDistributor(Long productId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row subscriber = new Row("ADSDBSyncDistribution");
         subscriber.set("PRODUCT_ID", productId);
         subscriber.set("LAST_EVENT_ID", "0");
         dataObject.addRow(subscriber);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var3) {
         out.log(Level.SEVERE, "Exception while adding new distributor-" + var3);
      }
   }

   public static void synchronizeNow() {
      CommonFixedThreadExecutor.getInstance().execute(new PriorityQueueFieldRunnable(Priority.MEDIUM) {
         @Override
         public void run() {
            DBSynchronizer.syncWithSubscribers();
         }
      });
   }

   public static boolean isDBSyncModuleConfigured(String moduleName) {
      return moduleTableMap.containsKey(moduleName);
   }

   static {
      try {
         moduleTableMap = getModuleTableMap();
         if (batchSyncEventCount == -1) {
            String eventCount = getADSDBSyncParamValue(CommonUtil.getProductId(), "BATCH_SYNC_EVENT_COUNT");
            batchSyncEventCount = eventCount != null ? Integer.parseInt(eventCount) : -1;
         }

         if (batchSyncRowCount == -1) {
            String rowCount = getADSDBSyncParamValue(CommonUtil.getProductId(), "BATCH_SYNC_ROW_COUNT");
            batchSyncRowCount = rowCount != null ? Integer.parseInt(rowCount) : -1;
         }

         if (modules == null) {
            moduleDetails = getADSDBSyncParamValue(CommonUtil.getProductId(), "BATCH_SYNC_MODULES");
            modules = moduleDetails.split(",");
         }
      } catch (Exception var1) {
         out.log(Level.INFO, "Batch sync parameters not available ");
      }
   }
}
