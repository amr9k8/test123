package com.manageengine.ads.fw.common.db;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.io.Closeable;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class DBUtil {
   private static final Logger LOGGER = Logger.getLogger(DBUtil.class.getName());

   public static Criteria andCriteria(Criteria... lCriteria) {
      return combineCriteria(" AND ", lCriteria);
   }

   public static Criteria orCriteria(Criteria... lCriteria) {
      return combineCriteria(" OR ", lCriteria);
   }

   public static Criteria combineCriteria(String condition, Criteria... lCriteria) {
      Criteria resultCriteria = null;

      for (Criteria criteria : lCriteria) {
         if (criteria != null) {
            if (resultCriteria == null) {
               resultCriteria = criteria;
            } else if (condition.equals(" AND ")) {
               resultCriteria = resultCriteria.and(criteria);
            } else {
               resultCriteria = resultCriteria.or(criteria);
            }
         }
      }

      return resultCriteria;
   }

   public static Object getColumnValue(String tableName, String columnName, Criteria givenCriteria) {
      return getColumnValue(tableName, columnName, givenCriteria, true);
   }

   public static Object getColumnValue(String tableName, String columnName, Criteria givenCriteria, boolean isCachedData) {
      try {
         DataObject dataObject = isCachedData
            ? CommonUtil.getCachedPersistence().get(tableName, givenCriteria)
            : CommonUtil.getPersistence().get(tableName, givenCriteria);
         if (!dataObject.isEmpty()) {
            Row matchedFirstRow = dataObject.getFirstRow(tableName);
            return matchedFirstRow.get(columnName);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting column values", (Throwable)var6);
      }

      return null;
   }

   public static Iterator getRows(String tableName, Criteria givenCriteria) {
      return getRows(tableName, givenCriteria, true);
   }

   public static Iterator getRows(String tableName, Criteria givenCriteria, boolean isCachedData) {
      try {
         DataObject dataObject = isCachedData
            ? CommonUtil.getCachedPersistence().get(tableName, givenCriteria)
            : CommonUtil.getPersistence().get(tableName, givenCriteria);
         if (!dataObject.isEmpty()) {
            return dataObject.getRows(tableName);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting rows", (Throwable)var4);
      }

      return null;
   }

   public static Row getFirstRow(String tableName, Criteria givenCriteria) {
      return getFirstRow(tableName, givenCriteria, true);
   }

   public static Row getFirstRow(String tableName, Criteria givenCriteria, boolean isCachedData) {
      try {
         DataObject dataObject = isCachedData
            ? CommonUtil.getCachedPersistence().get(tableName, givenCriteria)
            : CommonUtil.getPersistence().get(tableName, givenCriteria);
         if (!dataObject.isEmpty()) {
            return dataObject.getFirstRow(tableName);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting row", (Throwable)var4);
      }

      return null;
   }

   public static boolean updateRow(String tableName, Criteria givenCriteria, JSONObject rowDataAsJSON) {
      try {
         DataObject exp = CommonUtil.getPersistence().get(tableName, givenCriteria);
         if (!exp.isEmpty()) {
            Row matchedFirstRow = exp.getFirstRow(tableName);
            Iterator eachColumnIterator = rowDataAsJSON.keys();

            while (eachColumnIterator.hasNext()) {
               String columnName = (String)eachColumnIterator.next();
               matchedFirstRow.set(columnName, rowDataAsJSON.get(columnName));
            }

            exp.updateRow(matchedFirstRow);
            CommonUtil.getPersistence().update(exp);
            return true;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while updating", (Throwable)var7);
      }

      return false;
   }

   public static boolean updateRows(String tableName, Criteria givenCriteria, String columnName, String columnValue) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, givenCriteria);
         if (!dataObject.isEmpty()) {
            Iterator paramIterator = dataObject.getRows(tableName);
            Row row = new Row(tableName);
            Object value = MetaDataUtil.convert(columnValue, row.getColumnType(columnName));

            while (paramIterator.hasNext()) {
               row = (Row)paramIterator.next();
               row.set(columnName, value);
               dataObject.updateRow(row);
            }

            CommonUtil.getPersistence().update(dataObject);
            return true;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while updating rows", (Throwable)var8);
      }

      return false;
   }

   public static boolean addRow(String tableName, JSONObject rowDataAsJSON) {
      try {
         Persistence persistence = CommonUtil.getPersistence();
         DataObject dataObject = persistence.constructDataObject();
         Row row = new Row(tableName);
         Iterator eachColumnIterator = rowDataAsJSON.keys();

         while (eachColumnIterator.hasNext()) {
            String columnName = (String)eachColumnIterator.next();
            row.set(columnName, rowDataAsJSON.get(columnName));
         }

         dataObject.addRow(row);
         persistence.add(dataObject);
         return true;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while adding Row", (Throwable)var7);
         return false;
      }
   }

   public static Row getFirstRow(String tableName, String columnName, Criteria criteria, boolean sortAscending) {
      return getFirstRow(tableName, columnName, criteria, sortAscending, true);
   }

   public static Row getFirstRow(String tableName, String columnName, Criteria criteria, boolean sortAscending, boolean isCachedData) {
      try {
         Row row = null;
         SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
         query.addSelectColumn(Column.getColumn(tableName, "*"));
         SortColumn sortColumn = new SortColumn(Column.getColumn(tableName, columnName), sortAscending);
         query.addSortColumn(sortColumn);
         query.setCriteria(criteria);
         DataObject dataObject = isCachedData ? DBHandler.getCachedReadPersistence().get(query) : DBHandler.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            row = dataObject.getFirstRow(tableName);
         }

         return row;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while fetching row", (Throwable)var9);
         return null;
      }
   }

   public static Iterator getRows(String tableName, String columnName, boolean sortAscending) {
      return getRows(tableName, columnName, sortAscending, null);
   }

   public static Iterator getRows(String tableName, String columnName, boolean sortAscending, Criteria criteria) {
      return getRows(tableName, columnName, sortAscending, criteria, true);
   }

   public static Iterator getRows(String tableName, String columnName, boolean sortAscending, Criteria criteria, boolean isCachedData) {
      try {
         Iterator iterator = null;
         SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
         query.addSelectColumn(Column.getColumn(tableName, "*"));
         SortColumn sortColumn = new SortColumn(Column.getColumn(tableName, columnName), sortAscending);
         query.addSortColumn(sortColumn);
         if (criteria != null) {
            query.setCriteria(criteria);
         }

         DataObject dataObject = isCachedData ? DBHandler.getCachedReadPersistence().get(query) : DBHandler.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            iterator = dataObject.getRows(tableName);
         }

         return iterator;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while fetching row", (Throwable)var9);
         return null;
      }
   }

   public static boolean updateColumn(String tableName, Criteria givenCriteria, String columnName, String columnValue) {
      try {
         DataObject e = CommonUtil.getPersistence().get(tableName, givenCriteria);
         if (!e.isEmpty()) {
            Row matchedFirstRow = e.getFirstRow(tableName);
            matchedFirstRow.set(columnName, MetaDataUtil.convert(columnValue, matchedFirstRow.getColumnType(columnName)));
            e.updateRow(matchedFirstRow);
            CommonUtil.getPersistence().update(e);
            return true;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while updating column", (Throwable)var6);
      }

      return false;
   }

   public static boolean updateColumns(String tableName, Criteria givenCriteria, HashMap<String, String> columnDetails) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, givenCriteria);
         if (!dataObject.isEmpty()) {
            Row matchedFirstRow = dataObject.getFirstRow(tableName);

            for (String key : columnDetails.keySet()) {
               matchedFirstRow.set(key, MetaDataUtil.convert(String.valueOf(columnDetails.get(key)), matchedFirstRow.getColumnType(String.valueOf(key))));
               dataObject.updateRow(matchedFirstRow);
            }

            CommonUtil.getPersistence().update(dataObject);
            return true;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.INFO, var7.getMessage(), (Throwable)var7);
      }

      return false;
   }

   public static boolean isMSSQL() {
      try {
         String dbType = DBHandler.getRelationalAPI().getDBAdapter().getDBType();
         return "mssql".equalsIgnoreCase(dbType);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error in ExternalDBHandler.isMSSQL - ", (Throwable)var1);
         return false;
      }
   }

   public static boolean isMySQL() {
      try {
         String dbType = DBHandler.getRelationalAPI().getDBAdapter().getDBType();
         return "mysql".equalsIgnoreCase(dbType);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error in ExternalDBHandler.isMySQL - ", (Throwable)var1);
         return false;
      }
   }

   public static List<Column> getSelectColumnListWithAlias(String tableName, String[] columnLists) {
      List<Column> addSelectColumnList = new ArrayList<>();

      for (String columnList : columnLists) {
         addSelectColumnList.add(Column.getColumn(tableName, columnList, tableName + "_" + columnList));
      }

      return addSelectColumnList;
   }

   public static Object[] getValuesFromDO(DataObject dao, String tableName, String columnName) throws DataAccessException {
      Object[] retArr = null;
      if (dao.size(tableName) != -1) {
         retArr = new Object[dao.size(tableName)];
         int i = 0;
         Iterator<Row> iter = dao.getRows(tableName);

         while (iter.hasNext()) {
            Row row = iter.next();
            retArr[i++] = row.get(columnName);
         }
      }

      return retArr;
   }

   public static List<Object> getValuesFromDO(DataObject dao, String tableName, String columnName, Criteria cri) throws DataAccessException {
      List<Object> retList = new ArrayList<>();
      Iterator<Row> iter = dao.getRows(tableName, cri);

      while (iter.hasNext()) {
         retList.add(iter.next().get(columnName));
      }

      return retList;
   }

   public static List<Row> getListOfRows(DataObject dao, String tableName, Criteria cri) throws DataAccessException {
      List<Row> retList = new ArrayList<>();
      if (!dao.isEmpty()) {
         Iterator<Row> iter = dao.getRows(tableName, cri);

         while (iter.hasNext()) {
            retList.add(iter.next());
         }
      }

      return retList;
   }

   public static void safeClose(ResultSet rs, DataSet ds, Statement stmt, PreparedStatement pStmt, Connection con) {
      try {
         if (rs != null) {
            rs.close();
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception while closing Result set", (Throwable)var10);
         ResultSet var11 = null;
      }

      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while closing Data Set", (Throwable)var9);
         DataSet var12 = null;
      }

      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (Exception var8) {
         Statement var13 = null;
         LOGGER.log(Level.SEVERE, "Exception while closing statement", (Throwable)var8);
      }

      try {
         if (pStmt != null) {
            pStmt.close();
         }
      } catch (Exception var7) {
         PreparedStatement var14 = null;
         LOGGER.log(Level.SEVERE, "Exception while closing PreparedStatement", (Throwable)var7);
      }

      try {
         if (con != null) {
            con.close();
         }
      } catch (Exception var6) {
         Connection var15 = null;
         LOGGER.log(Level.SEVERE, "Exception while closing connection", (Throwable)var6);
      }
   }

   public static void safeClose(Closeable closeable) {
      if (closeable != null) {
         try {
            closeable.close();
         } catch (Exception var2) {
            Closeable var3 = null;
         }
      }
   }

   public static DataObject getDataObject(String tableName, String criteriaCol, Object critVal) throws DataAccessException {
      return getDataObject(tableName, criteriaCol, critVal, 0);
   }

   public static DataObject getDataObject(String tableName, String criteriaCol, Object critVal, int queryConstant) throws DataAccessException {
      Criteria crit = null;
      if (criteriaCol != null) {
         crit = new Criteria(Column.getColumn(tableName, criteriaCol), critVal, queryConstant, false);
      }

      return CommonUtil.getPersistence().get(tableName, crit);
   }

   public static DataObject getDataObject(Persistence per, String tableName, String criteriaCol, Object critVal) throws DataAccessException {
      Criteria crit = null;
      if (criteriaCol != null) {
         crit = new Criteria(Column.getColumn(tableName, criteriaCol), critVal, 0, false);
      }

      return per.get(tableName, crit);
   }

   public static Row getRowFromTable(String tableName, Criteria criteria) throws DataAccessException {
      DataObject dataObject = CommonUtil.getPersistence().get(tableName, criteria);
      return dataObject.isEmpty() ? null : dataObject.getFirstRow(tableName);
   }

   public static Object getRowFromTable(String tableName, String criteriaCol, Object critVal) throws DataAccessException {
      return getRowFromTable(tableName, criteriaCol, critVal, 0);
   }

   public static Object getRowFromTable(String tableName, String criteriaCol, Object critVal, int queryConstant) throws DataAccessException {
      DataObject dataObj = getDataObject(tableName, criteriaCol, critVal, queryConstant);
      return dataObj.isEmpty() ? null : dataObj.getFirstRow(tableName);
   }

   public static Object getRowFromTable(Persistence per, String tableName, String criteriaCol, Object critVal) throws DataAccessException {
      Criteria crit = criteriaCol != null ? new Criteria(Column.getColumn(tableName, criteriaCol), critVal, 0) : null;
      DataObject dobj = per.get(tableName, crit);
      return dobj.isEmpty() ? null : dobj.getFirstRow(tableName);
   }

   public static SelectQuery getJoinQuery(
      String tableName, String joinTableName, String tableColName, String joinTableColName, int joinType, Criteria joinCriteria
   ) {
      SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
      query.addJoin(new Join(tableName, joinTableName, new String[]{tableColName}, new String[]{joinTableColName}, joinType));
      if (joinCriteria != null) {
         query.setCriteria(joinCriteria);
      }

      return query;
   }

   public static Range constructRange(Integer page_number, Integer page_size) {
      Integer startIndex = (page_number - 1) * page_size + 1;
      return new Range(startIndex, page_size);
   }

   public static int getUnmodifiedQueryCount(SelectQuery query) {
      int count = 0;
      DataSet dataSet = null;
      Connection connection = null;

      try {
         SelectQuery select = (SelectQuery)query.clone();

         for (SortColumn sortColumn : select.getSortColumns()) {
            select.removeSortColumn(sortColumn);
         }

         DerivedTable derivedTable = new DerivedTable("COUNT_TABLE", select);
         RelationalAPI relationalAPI = DBHandler.getRelationalAPI();
         connection = relationalAPI.getConnection();
         SelectQuery sq = new SelectQueryImpl(derivedTable);
         Column countColumn = new Column(null, "*");
         countColumn.setColumnAlias("COUNT_COLUMN");
         sq.addSelectColumn(countColumn.count());
         String sqlString = relationalAPI.getDBAdapter().getSQLGenerator().getSQLForSelect(sq);
         dataSet = relationalAPI.executeQuery(sq, connection, sqlString);
         if (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception in getUnmodifiedQueryCount", (Throwable)var14);
      } finally {
         safeClose(null, dataSet, null, null, connection);
      }

      return count;
   }

   public static boolean updateColumn(String tableName, Criteria givenCriteria, String columnName, Object columnValue) throws BaseStatusCode {
      try {
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, givenCriteria);
         if (!dataObject.isEmpty()) {
            Row matchedFirstRow = dataObject.getFirstRow(tableName);
            matchedFirstRow.set(columnName, columnValue);
            dataObject.updateRow(matchedFirstRow);
            CommonUtil.getPersistence().update(dataObject);
            return true;
         } else {
            return false;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while updating column", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(7432);
      }
   }

   public static boolean deleteRow(String tableName, Criteria criteria) throws BaseStatusCode {
      try {
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, criteria);
         if (!dataObject.isEmpty()) {
            Row matchedFirstRow = dataObject.getFirstRow(tableName);
            dataObject.deleteRow(matchedFirstRow);
            CommonUtil.getPersistence().update(dataObject);
            return true;
         } else {
            return false;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while deleting row", (Throwable)var4);
         throw BaseStatusCode.getBaseStatusCode(7433);
      }
   }

   public static JSONObject getRowAsJSON(Row row, JSONObject jsonRow) throws JSONException {
      if (row != null) {
         JSONObject rowObj = row.getAsJSON();
         Iterator<String> it = rowObj.keys();

         while (it.hasNext()) {
            String key = it.next();
            Object val = rowObj.get(key);
            jsonRow.put(key.toUpperCase(), val);
         }
      }

      return jsonRow;
   }

   @Deprecated
   public static JSONObject getRowAsJSON(Row row) throws JSONException {
      return getRowAsJSON(row, new JSONObject());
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
         LOGGER.log(Level.SEVERE, "Exception in getValidDBObjectName :: ", (Throwable)var2);
      }

      return name;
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
         LOGGER.log(Level.SEVERE, "Exception while getting count", (Throwable)var11);
      } finally {
         closeDataSetAndConnection(dataSet, connection);
      }

      return count;
   }

   public static void closeDataSetAndConnection(DataSet dataSet, Connection connection) {
      try {
         if (dataSet != null) {
            dataSet.close();
         }
      } catch (SQLException var4) {
         LOGGER.log(Level.SEVERE, "Exception while closing connection", (Throwable)var4);
      }

      try {
         if (connection != null) {
            connection.close();
         }
      } catch (SQLException var3) {
         LOGGER.log(Level.SEVERE, "Exception while closing connection", (Throwable)var3);
      }
   }

   public static void deleteRows(String tableName, Criteria crit) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, crit);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows(tableName);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               dataObject.deleteRow(r);
            }

            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, var5.getMessage(), (Throwable)var5);
      }
   }
}
