package com.manageengine.adssp.server.db.util;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.FilterReadOnlyQueries;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.util.CommonUtil;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class DBUtil {
   public static final int DELETE_BATCH_SIZE = 200;
   private static final Logger LOGGER = Logger.getLogger(DBUtil.class.getName());
   public static final int SEMICOLON = 59;
   private static final Pattern JTDS_PATTERN = Pattern.compile("jdbc:jtds:sqlserver://([^:/]+)(?::([0-9]+))?;");
   private static final Pattern JDBC_PATTERN = Pattern.compile("jdbc:sqlserver://([^:/]+)(?::([0-9]+))?;");

   public static Persistence getPersistence(boolean... flags) {
      return flags.length > 0 && flags[0]
         ? (Persistence)PersistenceFactory.getPersistence(PersistenceFactory.SSPPersistenceBean.DBSync)
         : (Persistence)PersistenceFactory.getPersistence(PersistenceFactory.SSPPersistenceBean.Default);
   }

   public static ReadOnlyPersistence getCachedPersistence() {
      return (ReadOnlyPersistence)PersistenceFactory.getPersistence(PersistenceFactory.SSPPersistenceBean.Cached);
   }

   public static Persistence getPersistenceLite() {
      return (Persistence)PersistenceFactory.getPersistence(PersistenceFactory.SSPPersistenceBean.Lite);
   }

   public static boolean isDBConnectionAlive() {
      Connection connection = null;

      boolean var2;
      try {
         connection = RelationalAPI.getInstance().getConnection();
         return !connection.isClosed();
      } catch (Exception var6) {
         var2 = false;
      } finally {
         CommonUtil.closeResources(connection);
      }

      return var2;
   }

   public static void closeQuietly(Connection conn, DataSet dataSet) {
      if (dataSet != null) {
         try {
            dataSet.close();
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, " :: Exception in closeQuietly :: " + var4.getMessage(), (Throwable)var4);
         }
      }

      if (conn != null) {
         try {
            conn.close();
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, " :: Exception in closeQuietly :: " + var3.getMessage(), (Throwable)var3);
         }
      }
   }

   public static void closeQuietly(Connection conn, ResultSet resultSet) {
      if (resultSet != null) {
         try {
            resultSet.close();
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, " :: Exception in closeQuietly :: " + var4.getMessage(), (Throwable)var4);
         }
      }

      if (conn != null) {
         try {
            conn.close();
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, " :: Exception in closeQuietly :: " + var3.getMessage(), (Throwable)var3);
         }
      }
   }

   public static void closeQuietly(Connection conn, ResultSet resultSet, Statement stmt) {
      if (resultSet != null) {
         try {
            resultSet.close();
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, " :: Exception in closeQuietly :: " + var6.getMessage(), (Throwable)var6);
         }
      }

      if (stmt != null) {
         try {
            stmt.close();
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, " :: Exception in closeQuietly :: " + var5.getMessage(), (Throwable)var5);
         }
      }

      if (conn != null) {
         try {
            conn.close();
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, " :: Exception in closeQuietly :: " + var4.getMessage(), (Throwable)var4);
         }
      }
   }

   public static Integer getCount(SelectQuery sq) {
      Connection connection = null;
      DataSet dataSet = null;
      Integer ret = null;

      try {
         Column countColumn = new Column(null, "*");
         sq.addSelectColumn(countColumn.count());
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            ret = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " :: Exception in getCount :: " + var9.getMessage(), (Throwable)var9);
      } finally {
         closeQuietly(connection, dataSet);
      }

      return ret;
   }

   public static boolean isBundledDB() {
      try {
         String builtInDb = PersistenceInitializer.getConfigurationValue("StartDBServer");
         boolean isBuiltInDb = builtInDb != null && builtInDb.equalsIgnoreCase("true");
         if (!isBuiltInDb) {
            return false;
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, " :: Exception in isBundledDB :: " + var2.getMessage(), (Throwable)var2);
      }

      return true;
   }

   public static boolean isBundledPostgresDB() {
      try {
         String builtInDb = PersistenceInitializer.getConfigurationValue("StartDBServer");
         boolean isBuiltInDb = builtInDb != null
            && builtInDb.equalsIgnoreCase("true")
            && PersistenceInitializer.getConfigurationValue("DBName").equalsIgnoreCase("postgres");
         if (!isBuiltInDb) {
            return false;
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, " :: Exception in isBundledDB :: " + var2.getMessage(), (Throwable)var2);
      }

      return true;
   }

   public static boolean isMSSQL() {
      String dbName = PersistenceInitializer.getConfigurationValue("DBName");
      return dbName.equalsIgnoreCase("MSSQL");
   }

   public static boolean isMySQL4() {
      Connection connection = null;
      boolean isMySQL4 = false;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         DatabaseMetaData dbm = connection.getMetaData();
         int dbVersion = dbm.getDatabaseMajorVersion();
         String dbName = dbm.getDatabaseProductName();
         LOGGER.log(Level.INFO, "DB NAME : VERSION :::::::::::::::: " + dbName + ":" + dbVersion);
         if ("MySQL".equalsIgnoreCase(dbName) && dbVersion < 5) {
            isMySQL4 = true;
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " :: Exception in isMySQL4 :: " + var9.getMessage(), (Throwable)var9);
      } finally {
         closeQuietly(connection, (DataSet)null);
      }

      return isMySQL4;
   }

   public static String getValidDBObjectName(String name) {
      try {
         if (Character.isDigit(name.charAt(0))) {
            String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
            if (!dbServerName.equalsIgnoreCase("mysql")) {
               name = "_" + name;
            }
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, " :: Exception in getValidDBObjectName :: " + var2.getMessage(), (Throwable)var2);
      }

      return name;
   }

   public static boolean isRowExist(String tableName, Criteria criteria, PersistenceFactory.SSPPersistenceBean... persistenceType) {
      try {
         DataObject dataObject = getDataObject(tableName, criteria, persistenceType);
         return !dataObject.isEmpty();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " :: Exception in isRowExist :: " + var4.getMessage(), (Throwable)var4);
         return false;
      }
   }

   public static boolean isRowExist(
      String[] columnNames,
      Object[] columnValues,
      int[] comparators,
      boolean[] isAnd,
      String tableName,
      PersistenceFactory.SSPPersistenceBean... persistenceType
   ) {
      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, columnNames[0]), columnValues[0], comparators[0]);

         for (int i = 1; i < columnNames.length; i++) {
            Criteria criteriaToBeMerged = new Criteria(Column.getColumn(tableName, columnNames[i]), columnValues[i], comparators[i]);
            crit = isAnd[i - 1] ? crit.and(criteriaToBeMerged) : crit.or(criteriaToBeMerged);
         }

         return isRowExist(tableName, crit, persistenceType);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " :: Exception in isRowExist :: " + var9.getMessage(), (Throwable)var9);
         return false;
      }
   }

   public static JSONArray getTableData(String tableName, Criteria givenCriteria, PersistenceFactory.SSPPersistenceBean... persistenceType) {
      JSONArray datasJSONArray = null;

      try {
         DataObject dataObject = getDataObject(tableName, givenCriteria, persistenceType);
         if (dataObject != null) {
            datasJSONArray = new JSONArray();
            Iterator rowIterator = dataObject.getRows(tableName);

            while (rowIterator.hasNext()) {
               Row eachRow = (Row)rowIterator.next();
               datasJSONArray.put(getRowAsJSON(eachRow));
            }

            return datasJSONArray;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, " :: Exception in getTableData :: " + var7.getMessage(), (Throwable)var7);
      }

      return datasJSONArray;
   }

   public static JSONArray getTableData(String tableName, Criteria givenCriteria, List columns, PersistenceFactory.SSPPersistenceBean... persistenceType) {
      JSONArray datasJSONArray = null;

      try {
         DataObject dataObject = getDataObject(tableName, givenCriteria, persistenceType);
         if (dataObject != null) {
            datasJSONArray = new JSONArray();
            Iterator rowIterator = dataObject.getRows(tableName);

            while (rowIterator.hasNext()) {
               Row eachRow = (Row)rowIterator.next();
               datasJSONArray.put(getRowAsJSON(eachRow, columns));
            }

            return datasJSONArray;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, " :: Exception in getTableData :: " + var8.getMessage(), (Throwable)var8);
      }

      return datasJSONArray;
   }

   public static ArrayList getTableData(DataObject obj, String tableName) {
      ArrayList list = new ArrayList();

      try {
         Iterator it = obj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Properties p = new Properties();
            List columnNames = r.getColumns();

            for (int i = 0; i < columnNames.size(); i++) {
               String columnName = (String)columnNames.get(i);
               if (r.get(columnName) != null) {
                  p.put(columnName, r.get(columnName).toString());
               }
            }

            list.add(p);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " :: Exception in getTableData :: " + var9.getMessage(), (Throwable)var9);
      }

      return list;
   }

   public static ArrayList getTableData(DataObject obj, String tableName, String[] colArray) {
      ArrayList list = new ArrayList();

      try {
         Iterator it = obj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Properties p = new Properties();

            for (String s : colArray) {
               if (r.get(s) != null) {
                  p.put(s, r.get(s));
               }
            }

            list.add(p);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, " :: Exception in getTableData :: " + var11.getMessage(), (Throwable)var11);
      }

      return list;
   }

   public static int getRowsCount(String tableName) {
      return getRowsCount(tableName, null);
   }

   public static int getRowsCount(String tableName, Criteria crit, PersistenceFactory.SSPPersistenceBean... persistenceType) {
      try {
         DataObject dataObj = getDataObject(tableName, crit, persistenceType);
         if (!dataObj.isEmpty()) {
            return dataObj.size(tableName);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " :: Exception in getRowsCount :: " + var4.getMessage(), (Throwable)var4);
      }

      return -1;
   }

   public static JSONObject getRowData(String tableName, Criteria givenCriteria, PersistenceFactory.SSPPersistenceBean... persistenceType) {
      try {
         DataObject dataObject = getDataObject(tableName, givenCriteria, persistenceType);
         if (dataObject != null) {
            Row row = dataObject.getFirstRow(tableName);
            return getRowAsJSON(row);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, " :: Exception in getRowData :: " + var5.getMessage(), (Throwable)var5);
      }

      return null;
   }

   public static void getRowData(DataObject dataObject, String tableName, JSONObject responseJSON) {
      try {
         Row firstRow = dataObject.getFirstRow(tableName);

         for (String columnKey : firstRow.getColumns()) {
            responseJSON.put(columnKey, firstRow.get(columnKey));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, " :: Exception in getRowData :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void getRowData(DataObject dataObject, String tableName, Properties responseProps) {
      try {
         Row firstRow = dataObject.getFirstRow(tableName);

         for (String columnKey : firstRow.getColumns()) {
            if (firstRow.get(columnKey) != null) {
               responseProps.put(columnKey, firstRow.get(columnKey));
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, " :: Exception in getRowData :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getRowAsJSON(Row row, List columns) {
      JSONObject jsonObject = new JSONObject();
      getRowAsJSON(row, jsonObject, columns);
      return jsonObject != null && jsonObject.length() > 0 ? jsonObject : null;
   }

   public static JSONObject getRowAsJSON(Row row) {
      JSONObject jsonObject = new JSONObject();
      getRowAsJSON(row, jsonObject);
      return jsonObject != null && jsonObject.length() > 0 ? jsonObject : null;
   }

   public static void getRowAsJSON(Row row, JSONObject jsonObject) {
      try {
         List rowColumns = row.getColumns();
         getRowAsJSON(row, jsonObject, rowColumns);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, " :: Exception in getRowAsJSON :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void getRowAsJSON(Row row, JSONObject jsonObject, List rowColumns) {
      try {
         for (String columnName : rowColumns) {
            jsonObject.put(columnName, row.get(columnName));
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, " :: Exception in getRowAsJSON :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void getRowAsJSONSupressOverwrite(Row row, JSONObject jsonObject, List rowColumns) {
      try {
         for (String columnName : rowColumns) {
            if (!jsonObject.has(columnName)) {
               jsonObject.put(columnName, row.get(columnName));
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, " :: Exception in getRowAsJSONSupressOverwrite :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static JSONObject getAsJSON(Row row) {
      JSONObject json = new JSONObject();
      List<Object> values = row.getValues();
      List<String> columns = row.getColumns();

      for (int i = 0; i < values.size(); i++) {
         if (values.get(i) != null) {
            try {
               json.put(columns.get(i).toUpperCase(), values.get(i));
            } catch (JSONException var6) {
               LOGGER.log(Level.SEVERE, " :: Exception in getAsJSON :: " + var6.getMessage(), (Throwable)var6);
            }
         }
      }

      return json.length() == 0 ? null : json;
   }

   public static List<Object> getColumnValues(String tableName, String columnName) {
      return getColumnValues(tableName, columnName, null);
   }

   public static List<Object> getColumnValues(
      String tableName, String columnName, Criteria givenCriteria, PersistenceFactory.SSPPersistenceBean... persistenceType
   ) {
      try {
         DataObject dataObject = getDataObject(tableName, givenCriteria, persistenceType);
         if (!dataObject.isEmpty()) {
            Iterator eachRow = dataObject.getRows(tableName);
            List<Object> columnValues = new ArrayList<>();

            while (eachRow.hasNext()) {
               Row matchedFirstRow = (Row)eachRow.next();
               columnValues.add(matchedFirstRow.get(columnName));
            }

            return columnValues;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, " :: Exception in getColumnValues :: " + var8.getMessage(), (Throwable)var8);
      }

      return null;
   }

   public static Object getColumnValue(String tableName, String columnName, Criteria givenCriteria, PersistenceFactory.SSPPersistenceBean... persistenceType) {
      try {
         DataObject dataObject = getDataObject(tableName, givenCriteria, persistenceType);
         if (!dataObject.isEmpty()) {
            Row matchedFirstRow = dataObject.getFirstRow(tableName);
            return matchedFirstRow.get(columnName);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, " :: Exception in getColumnValue :: " + var6.getMessage(), (Throwable)var6);
      }

      return null;
   }

   public static JSONObject getColumnsValue(
      String tableName, String[] columnNames, Criteria givenCriteria, PersistenceFactory.SSPPersistenceBean... persistenceType
   ) {
      JSONObject jsonObject = new JSONObject();
      getColumnsValue(tableName, columnNames, givenCriteria, jsonObject, persistenceType);
      return jsonObject.length() > 0 ? jsonObject : null;
   }

   public static void getColumnsValue(
      String tableName, String[] columnNames, Criteria givenCriteria, JSONObject jsonObject, PersistenceFactory.SSPPersistenceBean... persistenceType
   ) {
      try {
         DataObject dataObject = getDataObject(tableName, givenCriteria, persistenceType);
         if (!dataObject.isEmpty()) {
            Row matchedFirstRow = dataObject.getFirstRow(tableName);

            for (int columnIndex = 0; columnIndex < columnNames.length; columnIndex++) {
               jsonObject.put(columnNames[columnIndex], matchedFirstRow.get(columnNames[columnIndex]));
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, " :: Exception in getColumnsValue :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static void delete(
      String tableName,
      String[] columnNames,
      Object[] columnValues,
      int[] comparators,
      boolean[] isAnd,
      PersistenceFactory.SSPPersistenceBean... persistenceType
   ) throws Exception {
      Criteria deleteCriteria = new Criteria(Column.getColumn(tableName, columnNames[0]), columnValues[0], comparators[0]);

      for (int i = 1; i < columnNames.length; i++) {
         Criteria criteriaToBeMerged = new Criteria(Column.getColumn(tableName, columnNames[i]), columnValues[i], comparators[i]);
         deleteCriteria = isAnd[i - 1] ? deleteCriteria.and(criteriaToBeMerged) : deleteCriteria.or(criteriaToBeMerged);
      }

      delete(deleteCriteria, persistenceType);
   }

   public static void delete(String tableName, String columnName, Object columnValue, int comparator, PersistenceFactory.SSPPersistenceBean... persistenceType) throws Exception {
      delete(tableName, new String[]{columnName}, new Object[]{columnValue}, new int[]{comparator}, null, persistenceType);
   }

   public static void addOrUpdate(
      String baseTableName,
      String keyColumnName,
      ArrayList guidList,
      Hashtable tableRowMap,
      Hashtable relationalMap,
      PersistenceFactory.SSPPersistenceBean... persistenceType
   ) {
      Connection connection = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         String[] guids = new String[guidList.size()];

         for (int i = 0; i < guidList.size(); i++) {
            guids[i] = (String)guidList.get(i);
         }

         Column col = new Column(baseTableName, keyColumnName);
         Criteria crit = new Criteria(col, guids, 8);
         LOGGER.log(Level.FINE, "Checking the old Values for the table to the SIDs Count " + guidList.size());
         DataObject baseDataObj = getDataObject(baseTableName, crit, persistenceType);
         add(baseDataObj, baseTableName, tableRowMap, persistenceType);
         processTables(baseTableName, keyColumnName, guids, tableRowMap, persistenceType);
         processRTTables(keyColumnName, guids, relationalMap, persistenceType);
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, " :: Exception in addOrUpdate :: " + var20.getMessage(), (Throwable)var20);
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (Exception var19) {
            LOGGER.log(Level.SEVERE, " :: Exception in addOrUpdate :: " + var19.getMessage(), (Throwable)var19);
         }
      }
   }

   public static boolean isTablePresentInDB(String tableName) {
      RelationalAPI relationalAPI = RelationalAPI.getInstance();
      Connection connection = null;

      try {
         connection = relationalAPI.getConnection();
         DBAdapter dbAdapter = relationalAPI.getDBAdapter();
         return dbAdapter.isTablePresentInDB(connection, null, tableName);
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Error in checking existence of table {0}", tableName);
      } finally {
         closeQuietly(connection, (DataSet)null);
      }

      return false;
   }

   public static void dropTable(String tableName) {
      RelationalAPI relationalAPI = RelationalAPI.getInstance();
      Connection connection = null;
      Statement statement = null;

      try {
         connection = relationalAPI.getConnection();
         statement = connection.createStatement();
         DBAdapter dbAdapter = relationalAPI.getDBAdapter();
         dbAdapter.dropTable(statement, tableName, false, null);
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Error in dropping table", (Throwable)var8);
      } finally {
         closeQuietly(connection, null, statement);
      }
   }

   private static void processTables(
      String baseTableName, String keyColumnName, String[] guids, Hashtable h, PersistenceFactory.SSPPersistenceBean... persistenceType
   ) {
      try {
         Enumeration e = h.keys();

         while (e.hasMoreElements()) {
            String tableName = (String)e.nextElement();
            if (!tableName.equalsIgnoreCase(baseTableName)) {
               Criteria crit = new Criteria(new Column(tableName, keyColumnName), guids, 8);
               DataObject dataObj = getDataObject(tableName, crit, persistenceType);
               add(dataObj, tableName, h, persistenceType);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " :: Exception in processTables :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   private static void processRTTables(String keyColumnName, String[] guids, Hashtable h, PersistenceFactory.SSPPersistenceBean... persistenceType) {
      try {
         Enumeration e = h.keys();

         while (e.hasMoreElements()) {
            String tableName = (String)e.nextElement();
            Criteria crit = new Criteria(new Column(tableName, keyColumnName), guids, 8);
            delete(crit, persistenceType);
            DataObject obj = constructDataObject(persistenceType);
            ArrayList list = (ArrayList)h.get(tableName);

            for (int i = 0; i < list.size(); i++) {
               Row r = (Row)list.get(i);
               Row row = obj.getRow(tableName, r);
               if (row == null) {
                  obj.addRow(r);
               }
            }

            LOGGER.log(Level.FINE, "Adding the new Values to the table " + tableName);
            addDataObject(obj, persistenceType);
            LOGGER.log(Level.FINE, "After adding the new Values to the table" + tableName);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, " :: Exception in processRTTables :: " + var12.getMessage(), (Throwable)var12);
      }
   }

   private static void add(DataObject obj, String tableName, Hashtable h, PersistenceFactory.SSPPersistenceBean... persistenceType) {
      try {
         ArrayList list = (ArrayList)h.get(tableName);

         for (int i = 0; i < list.size(); i++) {
            Row r = (Row)list.get(i);
            Row oldRow = obj.getRow(tableName, r);
            if (tableName.equals("ADSMUserCustomDetails")) {
               for (Object columnName : r.getColumns()) {
                  try {
                     MetaDataUtil.convert(r.get(columnName.toString()).toString(), r.getColumnType(columnName.toString()));
                  } catch (Exception var12) {
                     r.set(columnName.toString(), null);
                     LOGGER.log(Level.FINE, "Error in converting value to corresponding type for Column " + columnName.toString());
                  }
               }
            }

            if (oldRow == null) {
               updateLLT(r, tableName);
               obj.addRow(r);
            } else {
               updateRowValues(oldRow, r, tableName);
               obj.updateRow(oldRow);
            }
         }

         LOGGER.log(Level.FINE, "Adding the new Values to the table " + tableName);
         updateDataObject(obj, persistenceType);
         LOGGER.log(Level.FINE, "After adding the new Values to the table" + tableName);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, " :: Exception in add :: " + var13.getMessage(), (Throwable)var13);
      }
   }

   private static void updateLLT(Row newRow, String tableName) {
      try {
         int[] changedColumns = newRow.getChangedColumnIndex();
         int lastLogonIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("LAST_LOGON_TIME");
         int lastLogonTimestampIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("LAST_LOGON_TIMESTAMP");
         if (changedColumns != null) {
            for (int i = 0; i < changedColumns.length; i++) {
               if (changedColumns[i] == lastLogonIndex || changedColumns[i] == lastLogonTimestampIndex) {
                  long newLLT = (Long)newRow.get(lastLogonIndex);
                  long newLLTS = (Long)newRow.get(lastLogonTimestampIndex);
                  String dcLatest = (String)newRow.get("DOMAIN_CONTROLLER_NAME");
                  if (newLLT < newLLTS) {
                     newLLT = newLLTS;
                  }

                  newRow.set(lastLogonIndex, new Long(newLLT));
                  newRow.set(lastLogonTimestampIndex, new Long(newLLT));
                  newRow.set("DOMAIN_CONTROLLER_NAME", dcLatest);
                  break;
               }
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, " :: Exception in updateLLT :: " + var11.getMessage(), (Throwable)var11);
      }
   }

   private static void updateRowValues(Row oldRow, Row newRow, String tableName) {
      try {
         int[] changedColumns = newRow.getChangedColumnIndex();
         int lastLogonIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("LAST_LOGON_TIME");
         int lastLogonTimestampIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("LAST_LOGON_TIMESTAMP");
         int domainControllerIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("DOMAIN_CONTROLLER_NAME");

         for (int i = 0; i < changedColumns.length; i++) {
            if (changedColumns[i] == lastLogonIndex || changedColumns[i] == lastLogonTimestampIndex) {
               checkNewValues(oldRow, newRow, lastLogonIndex, lastLogonTimestampIndex);
            } else if (changedColumns[i] != domainControllerIndex) {
               Object obj = newRow.get(changedColumns[i]);
               oldRow.set(changedColumns[i], obj);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " :: Exception in updateRowValues :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   private static void checkNewValues(Row oldRow, Row newRow, int lastLogonIndex, int lastLogonTimestampIndex) {
      long oldVal = (Long)oldRow.get(lastLogonIndex);
      long newLLT = (Long)newRow.get(lastLogonIndex);
      long newLLTS = (Long)newRow.get(lastLogonTimestampIndex);
      String dcLatest = (String)newRow.get("DOMAIN_CONTROLLER_NAME");
      String dcOldest = (String)oldRow.get("DOMAIN_CONTROLLER_NAME");
      if (newLLT < newLLTS) {
         newLLT = newLLTS;
      }

      if (newLLT < oldVal) {
         newLLT = oldVal;
      } else {
         oldRow.set("DOMAIN_CONTROLLER_NAME", dcLatest);
      }

      oldRow.set(lastLogonIndex, new Long(newLLT));
      oldRow.set(lastLogonTimestampIndex, new Long(newLLT));
   }

   private static DataObject constructDataObject(PersistenceFactory.SSPPersistenceBean... persistenceType) throws Exception {
      DataObject dataObject = null;

      try {
         if (persistenceType != null && persistenceType.length > 0) {
            if (persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Default
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Lite
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.DBSync) {
               throw new Exception("Invalid type for SSPPersistenceBean: " + persistenceType);
            }

            dataObject = ((Persistence)PersistenceFactory.getPersistence(persistenceType[0])).constructDataObject();
         } else {
            dataObject = getPersistence().constructDataObject();
         }

         return dataObject;
      } catch (SQLException | DataAccessException var3) {
         LOGGER.log(Level.SEVERE, " :: Exception in constructDataObject method :: " + var3.getMessage(), (Throwable)var3);
         throw new Exception("DB Exception occured");
      }
   }

   public static DataObject getDataObject(String tableName, Criteria criteria, PersistenceFactory.SSPPersistenceBean... persistenceType) throws Exception {
      DataObject dataObject = null;

      try {
         if (persistenceType != null && persistenceType.length > 0) {
            if (persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Default
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Lite
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.DBSync) {
               if (persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Cached) {
                  throw new Exception("Invalid type for SSPPersistenceBean: " + persistenceType);
               }

               dataObject = getCachedPersistence().get(tableName, criteria);
            } else {
               dataObject = ((Persistence)PersistenceFactory.getPersistence(persistenceType[0])).get(tableName, criteria);
            }
         } else {
            dataObject = getPersistenceLite().get(tableName, criteria);
         }

         return dataObject;
      } catch (SQLException | DataAccessException var5) {
         LOGGER.log(Level.SEVERE, " :: Exception in getDataObject method :: " + var5.getMessage(), (Throwable)var5);
         throw new Exception("DB Exception occured");
      }
   }

   private static void addDataObject(DataObject dataObject, PersistenceFactory.SSPPersistenceBean... persistenceType) throws Exception {
      try {
         if (persistenceType != null && persistenceType.length > 0) {
            if (persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Default
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Lite
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.DBSync) {
               throw new Exception("Invalid type for SSPPersistenceBean: " + persistenceType);
            } else {
               ((Persistence)PersistenceFactory.getPersistence(persistenceType[0])).add(dataObject);
            }
         } else {
            getPersistence().add(dataObject);
         }
      } catch (SQLException | DataAccessException var3) {
         LOGGER.log(Level.SEVERE, " :: Exception in addDataObject method :: " + var3.getMessage(), (Throwable)var3);
         throw new Exception("DB Exception occured");
      }
   }

   private static void updateDataObject(DataObject dataObject, PersistenceFactory.SSPPersistenceBean... persistenceType) throws Exception {
      try {
         if (persistenceType != null && persistenceType.length > 0) {
            if (persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Default
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Lite
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.DBSync) {
               throw new Exception("Invalid type for SSPPersistenceBean: " + persistenceType);
            } else {
               ((Persistence)PersistenceFactory.getPersistence(persistenceType[0])).update(dataObject);
            }
         } else {
            getPersistence().update(dataObject);
         }
      } catch (SQLException | DataAccessException var3) {
         LOGGER.log(Level.SEVERE, " :: Exception in updateDataObject method :: " + var3.getMessage(), (Throwable)var3);
         throw new Exception("DB Exception occured");
      }
   }

   public static void delete(Criteria criteria, PersistenceFactory.SSPPersistenceBean... persistenceType) throws Exception {
      try {
         if (persistenceType != null && persistenceType.length > 0) {
            if (persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Default
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.Lite
               && persistenceType[0] != PersistenceFactory.SSPPersistenceBean.DBSync) {
               throw new Exception("Invalid type for SSPPersistenceBean: " + persistenceType);
            } else {
               ((Persistence)PersistenceFactory.getPersistence(persistenceType[0])).delete(criteria);
            }
         } else {
            getPersistence().delete(criteria);
         }
      } catch (SQLException | DataAccessException var3) {
         LOGGER.log(Level.SEVERE, " :: Exception in delete method :: " + var3.getMessage(), (Throwable)var3);
         throw new Exception("DB Exception occured");
      }
   }

   public static List<Object> getDistinctColumnValues(String tableName, String columnName) {
      List<Object> columnValues = new ArrayList<>();
      Connection con = null;
      DataSet ds = null;

      try {
         Table tab = new Table(tableName);
         SelectQuery sQuery = new SelectQueryImpl(tab);
         Column stdIdCol = Column.getColumn(tab.getTableName(), columnName).distinct();
         stdIdCol.setColumnAlias(columnName + "_Alias");
         sQuery.addSelectColumn(stdIdCol);
         RelationalAPI relapi = RelationalAPI.getInstance();
         con = relapi.getConnection();
         ds = relapi.executeQuery(sQuery, con);

         while (ds.next()) {
            columnValues.add(ds.getValue(columnName + "_Alias"));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, " :: Exception in getDistinctColumnValues :: " + var12.getMessage(), (Throwable)var12);
      } finally {
         closeQuietly(con, ds);
      }

      return columnValues;
   }

   public static void addRows(String tableName, JSONArray rows) {
      try {
         DataObject dataObject = com.manageengine.ads.fw.common.util.CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (int index = 0; index < rows.length(); index++) {
            JSONObject eachRow = rows.getJSONObject(index);
            Iterator rowIterator = eachRow.keys();
            Row newRow = new Row(tableName);

            while (rowIterator.hasNext()) {
               String columnName = (String)rowIterator.next();
               Object columnValue = eachRow.get(columnName);
               newRow.set(columnName, columnValue);
            }

            dataObject.addRow(newRow);
         }

         com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, ":: Exception in the addRows::" + var9.getMessage(), (Throwable)var9);
      }
   }

   public static Row getFirstRow(String tableName, Criteria criteria) {
      return com.manageengine.ads.fw.common.db.DBUtil.getFirstRow(tableName, criteria);
   }

   public static String getMickeyReadOnlyQuery(String query) {
      if (query.charAt(query.length() - 1) == ';') {
         query = query.substring(0, query.length() - 1);
      }

      return query;
   }

   public static Boolean isReadOnlyQuery(String query) {
      boolean isReadOnlyQuery = false;

      try {
         query = getMickeyReadOnlyQuery(query);
         FilterReadOnlyQueries.isReadOnly(query);
         isReadOnlyQuery = true;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, " :: Exception in isReadOnlyQuery :: " + var3.getMessage(), (Throwable)var3);
      }

      return isReadOnlyQuery;
   }

   public static JSONObject getKeyVsValueObjectFromDB(
      String tableName,
      String keyColumnName,
      String valueColumnName,
      Criteria crit,
      DataObject dataObject,
      PersistenceFactory.SSPPersistenceBean... persistenceType
   ) {
      JSONObject keyVsValueObject = new JSONObject();

      try {
         if (dataObject != null && crit != null) {
            dataObject = getDataObject(tableName, crit, persistenceType);
         }

         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows(tableName);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               keyVsValueObject.put(String.valueOf(r.get(keyColumnName)), String.valueOf(r.get(valueColumnName)));
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in getKeyVsValueObjectFromDB ", (Throwable)var9);
      }

      return keyVsValueObject;
   }

   public static boolean isColumnExists(String tableName, String columnName) {
      try {
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
         if (tableDef.hasColumn(columnName)) {
            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "::Exception occurred in isColumnExists method::" + var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   public static JSONObject parseMsSqlConnectionUrl(String url) {
      JSONObject parameters = new JSONObject();

      try {
         Pattern serverPattern = url.indexOf("jtds") != -1 ? JTDS_PATTERN : JDBC_PATTERN;
         Matcher serverMatcher = serverPattern.matcher(url);
         if (serverMatcher.find()) {
            parameters.put("server", serverMatcher.group(1));
            parameters.put("port", serverMatcher.group(2));
         }

         String paramsRegex = "([^;]+)=([^;]+)";
         Pattern paramsPattern = Pattern.compile(paramsRegex);
         Matcher paramsMatcher = paramsPattern.matcher(url);

         while (paramsMatcher.find()) {
            parameters.put(paramsMatcher.group(1).toLowerCase(), paramsMatcher.group(2));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "::Exception occurred in isColumnExists method::" + var7.getMessage(), (Throwable)var7);
      }

      return parameters;
   }
}
