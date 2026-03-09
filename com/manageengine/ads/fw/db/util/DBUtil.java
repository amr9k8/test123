package com.manageengine.ads.fw.db.util;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class DBUtil extends com.manageengine.ads.fw.common.db.DBUtil {
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public static void closeDataSetAndConnection(DataSet dataSet, Connection connection) {
      try {
         if (dataSet != null) {
            dataSet.close();
         }
      } catch (SQLException var4) {
         var4.printStackTrace();
      }

      try {
         if (connection != null) {
            connection.close();
         }
      } catch (SQLException var3) {
         var3.printStackTrace();
      }
   }

   public static Long getCount(SelectQuery sq) {
      Connection connection = null;
      DataSet dataSet = null;
      Long ret = 0L;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            ret = ret + 1L;
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      } finally {
         closeDataSetAndConnection(dataSet, connection);
      }

      return ret;
   }

   public static Long getCount(String tableName, Criteria crit) {
      Connection connection = null;
      DataSet dataSet = null;
      Long count = 0L;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         Column countColumn = Column.getColumn(null, "*");
         sq.addSelectColumn(countColumn.count());
         sq.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = new Long(((Integer)dataSet.getValue(1)).intValue());
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      } finally {
         closeDataSetAndConnection(dataSet, connection);
      }

      return count;
   }

   public static ArrayList<Column> getSelectColumnList(String tableName, String[] columnLists) {
      ArrayList<Column> addSelectColumnList = new ArrayList<>();

      for (String columnList : columnLists) {
         addSelectColumnList.add(Column.getColumn(tableName, columnList));
      }

      return addSelectColumnList;
   }

   public static int executeQuery(String query, Boolean isUpdate) {
      Connection conn = null;
      ResultSet rs = null;
      PreparedStatement stmt = null;
      int processedRow = 0;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         stmt = conn.prepareStatement(query);
         if (isUpdate) {
            processedRow = stmt.executeUpdate();
         } else {
            rs = stmt.executeQuery();
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      } finally {
         safeClose(rs, stmt, conn);
      }

      return processedRow;
   }

   public static void safeClose(ResultSet rs, Statement stmt, Connection con) {
      safeClose(rs, null, stmt, null, con);
   }

   public static void safeClose(ResultSet rs, DataSet ds, Statement stmt, PreparedStatement pStmt, Connection con) {
      try {
         if (rs != null) {
            rs.close();
         }
      } catch (Exception var10) {
         var10.printStackTrace();
         ResultSet var11 = null;
      }

      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var9) {
         var9.printStackTrace();
         DataSet var12 = null;
      }

      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (Exception var8) {
         Statement var13 = null;
         var8.printStackTrace();
      }

      try {
         if (pStmt != null) {
            pStmt.close();
         }
      } catch (Exception var7) {
         PreparedStatement var14 = null;
         var7.printStackTrace();
      }

      try {
         if (con != null) {
            con.close();
         }
      } catch (Exception var6) {
         Connection var15 = null;
         var6.printStackTrace();
      }
   }

   public static int getQueryResultCount(SelectQuery query, String tableName, String columnName, boolean isDistinct) {
      int count = 0;
      DataSet dataSet = null;
      Connection connection = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         SelectQuery sq = new SelectQueryImpl((Table)query.getTableList().get(0));

         for (Join j : query.getJoins()) {
            sq.addJoin(j);
         }

         sq.setCriteria(query.getCriteria());
         Column countColumn = Column.getColumn(tableName, columnName);
         if (isDistinct) {
            countColumn = countColumn.distinct();
         }

         GroupByClause gbc = query.getGroupByClause();
         boolean isGroupByQuery = false;
         if (gbc != null) {
            isGroupByQuery = true;
            sq.setGroupByClause(gbc);
         }

         countColumn = countColumn.count();
         countColumn.setColumnAlias("COUNT_COLUMN");
         sq.addSelectColumn(countColumn);
         dataSet = relationalAPI.executeQuery(sq, connection);

         int dataSetLen;
         for (dataSetLen = 0; dataSet.next(); dataSetLen++) {
            count = (Integer)dataSet.getValue(1);
         }

         if (isGroupByQuery) {
            count = dataSetLen;
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         safeClose(null, dataSet, null, null, connection);
      }

      return count;
   }

   public static int getQueryResultCount(SelectQuery query) {
      return getQueryResultCount(query, null, "*", false);
   }

   public static Long getTableSize(String tableName) {
      Long size = 0L;
      RelationalAPI relapi = RelationalAPI.getInstance();
      DBAdapter dbAdapter = relapi.getDBAdapter();
      Connection conn = null;
      DataSet ds = null;

      try {
         String dbType = dbAdapter.getDBType();
         conn = relapi.getConnection();
         String sql = "";
         String colName = "";
         if (dbType.equalsIgnoreCase("postgres")) {
            sql = "SELECT pg_table_size('" + tableName + "');";
            colName = "pg_table_size";
         } else if (dbType.equalsIgnoreCase("mssql")) {
            sql = "SELECT t.NAME AS TableName,p.rows AS RowCounts,  SUM(a.used_pages) * 8*1024 AS UsedSpace FROM sys.tables t ";
            sql = sql
               + " INNER JOIN sys.schemas s ON s.schema_id = t.schema_id INNER JOIN sys.indexes i ON t.OBJECT_ID = i.object_id INNER JOIN sys.partitions p ON i.object_id = p.OBJECT_ID AND i.index_id = p.index_id INNER JOIN sys.allocation_units a ON p.partition_id = a.container_id";
            sql = sql + " WHERE t.NAME='" + tableName + "'";
            sql = sql + " GROUP BY t.Name, s.Name, p.Rows ORDER BY s.Name, t.Name";
            colName = "UsedSpace";
         } else if (dbType.equalsIgnoreCase("mysql")) {
            colName = "table size";
            String dbName = dbAdapter.getDBName(conn);
            sql = "SELECT table_name, (data_length + index_length) \"table size\" FROM information_schema.TABLES WHERE table_schema = '"
               + dbName
               + "' AND table_name = '"
               + tableName
               + "';";
         }

         ds = relapi.executeQuery(sql, conn);
         if (ds.next()) {
            size = ds.getAsLong(colName);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         safeClose(null, ds, null, null, conn);
      }

      return size;
   }

   public static Long getTableHighestSize(Object tableNames) {
      Long size = 0L;
      RelationalAPI relapi = RelationalAPI.getInstance();
      DBAdapter dbAdapter = relapi.getDBAdapter();
      Connection conn = null;
      DataSet ds = null;

      try {
         String dbType = dbAdapter.getDBType();
         conn = relapi.getConnection();
         String sql = "";
         String colName = "";
         if (dbType.equalsIgnoreCase("postgres")) {
            sql = "SELECT pg_total_relation_size(C.oid) from pg_class C where relname in ("
               + tableNames
               + ")order by pg_total_relation_size(C.oid) desc limit 1";
            colName = "pg_total_relation_size";
         } else if (dbType.equalsIgnoreCase("mssql")) {
            sql = "SELECT top 1 t.NAME AS TableName,p.rows AS RowCounts,  SUM(a.used_pages) * 8*1024 AS UsedSpace FROM sys.tables t ";
            sql = sql
               + " INNER JOIN sys.schemas s ON s.schema_id = t.schema_id INNER JOIN sys.indexes i ON t.OBJECT_ID = i.object_id INNER JOIN sys.partitions p ON i.object_id = p.OBJECT_ID AND i.index_id = p.index_id INNER JOIN sys.allocation_units a ON p.partition_id = a.container_id";
            sql = sql + " WHERE t.NAME in (" + tableNames + ")";
            sql = sql + " GROUP BY t.Name, s.Name, p.Rows ORDER BY SUM(a.used_pages) * 8 * 1024 desc";
            colName = "UsedSpace";
         } else if (dbType.equalsIgnoreCase("mysql")) {
            colName = "table_size";
            String dbName = dbAdapter.getDBName(conn);
            sql = "SELECT table_name, (data_length + index_length) \"table_size\" FROM information_schema.TABLES WHERE table_schema = '"
               + dbName
               + "' AND table_name in ( "
               + tableNames
               + ") limit 1;";
         }

         ds = relapi.executeQuery(sql, conn);
         if (ds.next()) {
            size = ds.getAsLong(colName);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         safeClose(null, ds, null, null, conn);
      }

      return size;
   }

   public static JSONObject getDBAttributes() {
      RelationalAPI relapi = RelationalAPI.getInstance();
      DBAdapter dbAdapter = relapi.getDBAdapter();
      Connection conn = null;
      JSONObject params = new JSONObject();

      try {
         conn = relapi.getConnection();
         params.put("DB_TYPE", dbAdapter.getDBType());
         params.put("DB_NAME", dbAdapter.getDBName(conn));
         Class aClass = dbAdapter.getClass();
         Method method = null;

         try {
            method = aClass.getMethod("getSizeOfDB", Connection.class);
         } catch (NoSuchMethodException var11) {
            LOGGER.log(Level.INFO, "getSizeOfDB with connection as arg not exists", var11.getMessage());
         }

         if (method != null) {
            params.put("DB_SIZE", (Long)method.invoke(dbAdapter, conn));
         } else {
            method = aClass.getMethod("getSizeOfDB");
            params.put("DB_SIZE", (Long)method.invoke(dbAdapter));
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         safeClose(null, null, null, null, conn);
      }

      return params;
   }

   public static Boolean isBuiltInDB() throws Exception {
      String startDBServer = PersistenceInitializer.getConfigurationValue("StartDBServer");
      if (startDBServer == null || startDBServer.isEmpty()) {
         PersistenceInitializer.loadPersistenceConfigurations();
         startDBServer = PersistenceInitializer.getConfigurationValue("StartDBServer");
      }

      return Boolean.valueOf(startDBServer);
   }

   public static Long getMaxValue(String tableName, String columnName, Criteria criteria) {
      Connection connection = null;
      DataSet dataSet = null;
      Long maxValue = 0L;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         Column desiredColumn = Column.getColumn(tableName, columnName);
         sq.addSelectColumn(desiredColumn.maximum());
         sq.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            maxValue = (Long)dataSet.getValue(1);
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var16) {
            var16.printStackTrace();
         }
      }

      return maxValue;
   }

   public static JSONObject getRowAsJSON(Row row) throws JSONException {
      return getRowAsJSON(row, new JSONObject());
   }

   public static JSONObject getRowAsJSON(Row row, JSONObject jsonRow) throws JSONException {
      JSONObject rowObj = row.getAsJSON();
      Iterator<String> it = rowObj.keys();

      while (it.hasNext()) {
         String key = it.next();
         Object val = rowObj.get(key);
         jsonRow.put(key.toUpperCase(), val);
      }

      return jsonRow;
   }

   public static Long getMaxValue(SelectQuery query) {
      Connection connection = null;
      DataSet dataSet = null;
      Long maxValue = 0L;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            maxValue = (Long)dataSet.getValue(1);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var12) {
            var12.printStackTrace();
         }
      }

      return maxValue;
   }

   public static Long getUVHValues(String uvhString, String tableName) {
      Long uvh = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("UVHValues", "PATTERN"), uvhString, 0);
         if (tableName != null) {
            criteria = criteria.and(new Criteria(Column.getColumn("UVHValues", "TABLE_NAME"), tableName, 0));
         }

         DataObject dataObject = CommonUtil.getPersistence().get("UVHValues", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("UVHValues");
            uvh = (Long)row.get("GENVALUES");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return uvh;
   }
}
